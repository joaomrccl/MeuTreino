package com.meutreino.data

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlin.math.roundToInt

@Serializable
enum class ProgressionRuleType(val labelPt: String, val descriptionPt: String) {
  NONE("Desativada", "Sem cálculo automático de próxima meta"),
  LINEAR("Linear", "Sobe carga fixa quando bate a meta em todas as séries"),
  GREYSKULL_LP("Greyskull LP", "Aumenta carga conforme AMRAP final; recua 10% se falhar"),
  DOUBLE_PROGRESSION("Dupla progressão", "Sobe reps até o topo da faixa, depois sobe carga"),
  TRIPLE_PROGRESSION("Tripla progressão", "Sobe reps, depois adiciona série, depois sobe carga"),
  TIME_PROGRESSION("Progressão por tempo", "Aumenta a duração alvo quando conclui todas as séries"),
}

@Immutable
@Serializable
data class ProgressionRule(
  val type: ProgressionRuleType = ProgressionRuleType.NONE,
  val stepKg: Float = 2.5f,
  val repsMin: Int = 8,
  val repsMax: Int = 12,
  val setsMin: Int = 3,
  val setsMax: Int = 5,
  val timeStepSec: Int = 10,
  val stagnationSessions: Int = 3,
) {
  fun encode(): String = if (type == ProgressionRuleType.NONE) "" else OpenGymPlanParser.json.encodeToString(this)

  fun shortLabel(): String = when (type) {
    ProgressionRuleType.NONE -> "Desativada"
    ProgressionRuleType.LINEAR -> "Linear (+${WorkoutMath.formatWeight(stepKg)}kg)"
    ProgressionRuleType.GREYSKULL_LP -> "Greyskull LP (+${WorkoutMath.formatWeight(stepKg)}kg)"
    ProgressionRuleType.DOUBLE_PROGRESSION -> "Dupla ($repsMin–$repsMax reps)"
    ProgressionRuleType.TRIPLE_PROGRESSION -> "Tripla ($setsMin–$setsMax×$repsMin–$repsMax)"
    ProgressionRuleType.TIME_PROGRESSION -> "Tempo (+${timeStepSec}s)"
  }

  companion object {
    fun decode(raw: String): ProgressionRule {
      if (raw.isBlank()) return ProgressionRule()
      return runCatching { OpenGymPlanParser.json.decodeFromString<ProgressionRule>(raw) }
        .getOrDefault(ProgressionRule())
    }
  }
}

@Immutable
data class ProgressionSuggestion(
  val suggestedWeightKg: Float? = null,
  val suggestedReps: Int? = null,
  val suggestedSets: Int? = null,
  val suggestedDurationSec: Int? = null,
  val headline: String,
  val rationale: String,
  val isDeloadSuggestion: Boolean = false,
)

object ProgressionEngine {
  private fun roundToQuarter(v: Float): Float = (v * 4f).roundToInt() / 4f

  fun evaluate(
    rule: ProgressionRule,
    exerciseId: String,
    sessions: List<WorkoutSession>,
    trackingMode: TrackingMode = TrackingMode.REPS,
    plannedSetsCount: Int = 3,
  ): ProgressionSuggestion? {
    if (rule.type == ProgressionRuleType.NONE) return null

    val history = sessions
      .sortedBy { it.startedAt }
      .mapNotNull { session ->
        val working = session.sets
          .filter { it.exerciseId == exerciseId && it.setType != SetType.WARMUP }
          .sortedBy { it.setIndex }
        if (working.isEmpty()) null else working
      }

    val lastSets = history.lastOrNull() ?: return null
    val lastWeight = lastSets.maxOf { it.weightKg }
    val minRepsDone = lastSets.minOf { it.reps }
    val maxRepsDone = lastSets.maxOf { it.reps }
    val lastSetReps = lastSets.last().reps
    val step = rule.stepKg.coerceAtLeast(0.5f)

    // Detect stagnation over N consecutive sessions (no improvement in best estimated 1RM or total reps/time)
    val window = rule.stagnationSessions.coerceAtLeast(2)
    if (history.size >= window && trackingMode == TrackingMode.REPS && lastWeight > 0f) {
      val recent = history.takeLast(window)
      val scores = recent.map { sets ->
        sets.maxOf { WorkoutMath.estimate1Rm(it.weightKg, it.reps) }
      }
      val firstScore = scores.first()
      val peakRecent = scores.max()
      if (peakRecent <= firstScore + 0.01f && scores.last() <= firstScore + 0.01f) {
        val deloadWeight = roundToQuarter((lastWeight * 0.9f).coerceAtLeast(0f))
        return ProgressionSuggestion(
          suggestedWeightKg = deloadWeight,
          suggestedReps = rule.repsMin,
          headline = "Deload sugerido → ${WorkoutMath.formatWeight(deloadWeight)}kg",
          rationale = "Sem avanço de 1RM estimado nas últimas $window sessões (${WorkoutMath.formatWeight(lastWeight)}kg). Reduza ~10% para dissipar fadiga e voltar a progredir.",
          isDeloadSuggestion = true,
        )
      }
    }

    return when (rule.type) {
      ProgressionRuleType.NONE -> null

      ProgressionRuleType.LINEAR -> {
        if (minRepsDone >= rule.repsMin) {
          val nextW = roundToQuarter(lastWeight + step)
          ProgressionSuggestion(
            suggestedWeightKg = nextW,
            suggestedReps = rule.repsMin,
            headline = "+${WorkoutMath.formatWeight(step)}kg → ${WorkoutMath.formatWeight(nextW)}kg × ${rule.repsMin}",
            rationale = "Você completou ao menos ${rule.repsMin} reps em todas as séries com ${WorkoutMath.formatWeight(lastWeight)}kg.",
          )
        } else {
          ProgressionSuggestion(
            suggestedWeightKg = lastWeight,
            suggestedReps = rule.repsMin,
            headline = "Manter ${WorkoutMath.formatWeight(lastWeight)}kg · alvo ${rule.repsMin} reps",
            rationale = "Menor série anterior foi $minRepsDone reps (meta: ${rule.repsMin}). Consolide antes de subir carga.",
          )
        }
      }

      ProgressionRuleType.GREYSKULL_LP -> {
        when {
          lastSetReps >= rule.repsMax -> {
            val doubleStep = step * 2f
            val nextW = roundToQuarter(lastWeight + doubleStep)
            ProgressionSuggestion(
              suggestedWeightKg = nextW,
              suggestedReps = rule.repsMin,
              headline = "+${WorkoutMath.formatWeight(doubleStep)}kg → ${WorkoutMath.formatWeight(nextW)}kg",
              rationale = "Última série (AMRAP) atingiu $lastSetReps reps (≥ ${rule.repsMax}). Greyskull LP aplica salto duplo.",
            )
          }
          lastSetReps >= rule.repsMin -> {
            val nextW = roundToQuarter(lastWeight + step)
            ProgressionSuggestion(
              suggestedWeightKg = nextW,
              suggestedReps = rule.repsMin,
              headline = "+${WorkoutMath.formatWeight(step)}kg → ${WorkoutMath.formatWeight(nextW)}kg",
              rationale = "Última série atingiu $lastSetReps reps (meta ≥ ${rule.repsMin}). Progresso linear padrão.",
            )
          }
          else -> {
            val resetW = roundToQuarter((lastWeight * 0.9f).coerceAtLeast(0f))
            ProgressionSuggestion(
              suggestedWeightKg = resetW,
              suggestedReps = rule.repsMin,
              headline = "Reset -10% → ${WorkoutMath.formatWeight(resetW)}kg",
              rationale = "Última série ficou em $lastSetReps reps (< ${rule.repsMin}). Greyskull LP sugere reset de 10% para acumular volume no AMRAP.",
              isDeloadSuggestion = true,
            )
          }
        }
      }

      ProgressionRuleType.DOUBLE_PROGRESSION -> {
        if (minRepsDone >= rule.repsMax) {
          val nextW = roundToQuarter(lastWeight + step)
          ProgressionSuggestion(
            suggestedWeightKg = nextW,
            suggestedReps = rule.repsMin,
            headline = "+${WorkoutMath.formatWeight(step)}kg → ${WorkoutMath.formatWeight(nextW)}kg × ${rule.repsMin}",
            rationale = "Todas as séries atingiram o topo da faixa (${rule.repsMax} reps). Suba a carga e retorne para ${rule.repsMin} reps.",
          )
        } else {
          val targetReps = (minRepsDone + 1).coerceIn(rule.repsMin, rule.repsMax)
          ProgressionSuggestion(
            suggestedWeightKg = lastWeight,
            suggestedReps = targetReps,
            headline = "Manter ${WorkoutMath.formatWeight(lastWeight)}kg · buscar $targetReps reps",
            rationale = "Faixa ${rule.repsMin}–${rule.repsMax} reps: tente somar +1 rep nas séries abaixo de ${rule.repsMax}.",
          )
        }
      }

      ProgressionRuleType.TRIPLE_PROGRESSION -> {
        val currentSets = lastSets.size.coerceAtLeast(plannedSetsCount)
        when {
          minRepsDone < rule.repsMax -> {
            val targetReps = (minRepsDone + 1).coerceIn(rule.repsMin, rule.repsMax)
            ProgressionSuggestion(
              suggestedWeightKg = lastWeight,
              suggestedReps = targetReps,
              suggestedSets = currentSets,
              headline = "${currentSets}×$targetReps · ${WorkoutMath.formatWeight(lastWeight)}kg",
              rationale = "Passo 1 (reps): evolua até completar ${rule.repsMax} reps em todas as $currentSets séries.",
            )
          }
          currentSets < rule.setsMax -> {
            val nextSets = currentSets + 1
            ProgressionSuggestion(
              suggestedWeightKg = lastWeight,
              suggestedReps = rule.repsMin,
              suggestedSets = nextSets,
              headline = "Subir volume → ${nextSets} séries × ${rule.repsMin}",
              rationale = "Passo 2 (séries): você bateu ${rule.repsMax} reps em $currentSets séries. Adicione 1 série antes de subir carga.",
            )
          }
          else -> {
            val nextW = roundToQuarter(lastWeight + step)
            ProgressionSuggestion(
              suggestedWeightKg = nextW,
              suggestedReps = rule.repsMin,
              suggestedSets = rule.setsMin,
              headline = "+${WorkoutMath.formatWeight(step)}kg → ${rule.setsMin}×${rule.repsMin} (${WorkoutMath.formatWeight(nextW)}kg)",
              rationale = "Passo 3 (carga): atingiu ${rule.setsMax}×${rule.repsMax}. Suba carga e reinicie o ciclo em ${rule.setsMin} séries.",
            )
          }
        }
      }

      ProgressionRuleType.TIME_PROGRESSION -> {
        val nextSec = (maxRepsDone + rule.timeStepSec.coerceAtLeast(5)).coerceAtMost(3600)
        ProgressionSuggestion(
          suggestedDurationSec = nextSec,
          headline = "+${rule.timeStepSec}s → ${WorkoutMath.formatSeconds(nextSec)}",
          rationale = "Última marca foi ${WorkoutMath.formatSeconds(maxRepsDone)}. Avance ${rule.timeStepSec}s mantendo a qualidade técnica.",
        )
      }
    }
  }
}
