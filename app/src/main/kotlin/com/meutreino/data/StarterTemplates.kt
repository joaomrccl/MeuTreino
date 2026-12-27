package com.meutreino.data

import java.util.UUID

enum class StarterTemplate(
  val titlePt: String,
  val subtitlePt: String,
) {
  PPL("Push / Pull / Legs", "3 rotinas · Empurrar, Puxar e Pernas"),
  UPPER_LOWER("Upper / Lower", "2 rotinas · Superior e Inferior"),
  FULL_BODY("Full Body 3×", "2 rotinas alternadas (A / B) corpo inteiro"),
  STRONGLIFTS_5X5("Força 5×5", "2 rotinas (A / B) focadas em compostos pesados"),
  ;

  private data class SlotSpec(
    val keywords: List<String>,
    val fallbackTarget: String,
    val sets: Int,
    val reps: Int,
    val restSec: Int,
    val supersetGroup: String? = null,
  )

  private data class RoutineSpec(
    val name: String,
    val weekdays: List<Int>,
    val slots: List<SlotSpec>,
  )

  fun buildRoutines(catalog: List<Exercise>): List<Routine> {
    val specs = when (this) {
      PPL -> listOf(
        RoutineSpec(
          name = "Push",
          weekdays = listOf(1, 4),
          slots = listOf(
            SlotSpec(listOf("barbell bench press", "supino reto com barra"), "pectorals", 4, 8, 120),
            SlotSpec(listOf("incline dumbbell press", "supino inclinado com halteres"), "pectorals", 3, 10, 90),
            SlotSpec(listOf("dumbbell shoulder press", "desenvolvimento com halteres"), "shoulders", 3, 10, 90),
            SlotSpec(listOf("dumbbell lateral raise", "elevação lateral"), "shoulders", 3, 15, 60, "A"),
            SlotSpec(listOf("cable pushdown", "triceps pushdown", "tríceps corda"), "triceps", 3, 12, 60, "A"),
          ),
        ),
        RoutineSpec(
          name = "Pull",
          weekdays = listOf(2, 5),
          slots = listOf(
            SlotSpec(listOf("lat pulldown", "puxada frontal"), "lats", 4, 10, 90),
            SlotSpec(listOf("barbell bent over row", "remada curvada"), "upper back", 4, 8, 120),
            SlotSpec(listOf("seated cable row", "remada baixa"), "upper back", 3, 12, 90),
            SlotSpec(listOf("face pull", "rear delt"), "shoulders", 3, 15, 60, "A"),
            SlotSpec(listOf("dumbbell bicep curl", "rosca direta"), "biceps", 3, 12, 60, "A"),
          ),
        ),
        RoutineSpec(
          name = "Legs",
          weekdays = listOf(3, 6),
          slots = listOf(
            SlotSpec(listOf("barbell full squat", "barbell squat", "agachamento livre"), "quads", 4, 8, 150),
            SlotSpec(listOf("barbell romanian deadlift", "romanian deadlift", "stiff"), "hamstrings", 4, 10, 120),
            SlotSpec(listOf("sled 45", "leg press"), "quads", 3, 12, 90),
            SlotSpec(listOf("lying leg curl", "mesa flexora"), "hamstrings", 3, 12, 75),
            SlotSpec(listOf("standing calf raise", "panturrilha em pé"), "calves", 4, 15, 60),
          ),
        ),
      )

      UPPER_LOWER -> listOf(
        RoutineSpec(
          name = "Upper",
          weekdays = listOf(1, 4),
          slots = listOf(
            SlotSpec(listOf("barbell bench press", "supino reto"), "pectorals", 4, 8, 120),
            SlotSpec(listOf("barbell bent over row", "remada curvada"), "upper back", 4, 8, 120),
            SlotSpec(listOf("dumbbell shoulder press", "desenvolvimento"), "shoulders", 3, 10, 90),
            SlotSpec(listOf("lat pulldown", "puxada"), "lats", 3, 10, 90),
            SlotSpec(listOf("dumbbell bicep curl", "rosca"), "biceps", 3, 12, 60, "A"),
            SlotSpec(listOf("cable pushdown", "triceps"), "triceps", 3, 12, 60, "A"),
          ),
        ),
        RoutineSpec(
          name = "Lower",
          weekdays = listOf(2, 5),
          slots = listOf(
            SlotSpec(listOf("barbell full squat", "barbell squat", "agachamento"), "quads", 4, 8, 150),
            SlotSpec(listOf("romanian deadlift", "stiff"), "hamstrings", 4, 10, 120),
            SlotSpec(listOf("leg extension", "cadeira extensora"), "quads", 3, 12, 75),
            SlotSpec(listOf("seated leg curl", "lying leg curl", "flexora"), "hamstrings", 3, 12, 75),
            SlotSpec(listOf("standing calf raise", "calf raise"), "calves", 4, 15, 60),
          ),
        ),
      )

      FULL_BODY -> listOf(
        RoutineSpec(
          name = "Full Body A",
          weekdays = listOf(1, 5),
          slots = listOf(
            SlotSpec(listOf("barbell full squat", "barbell squat"), "quads", 3, 8, 150),
            SlotSpec(listOf("barbell bench press"), "pectorals", 3, 8, 120),
            SlotSpec(listOf("barbell bent over row"), "upper back", 3, 10, 90),
            SlotSpec(listOf("dumbbell lateral raise"), "shoulders", 3, 15, 60),
            SlotSpec(listOf("plank", "crunch"), "abs", 3, 15, 60),
          ),
        ),
        RoutineSpec(
          name = "Full Body B",
          weekdays = listOf(3),
          slots = listOf(
            SlotSpec(listOf("romanian deadlift", "barbell deadlift"), "hamstrings", 3, 8, 150),
            SlotSpec(listOf("dumbbell shoulder press", "overhead press"), "shoulders", 3, 8, 120),
            SlotSpec(listOf("lat pulldown", "pull-up"), "lats", 3, 10, 90),
            SlotSpec(listOf("leg press", "lunge"), "quads", 3, 12, 90),
            SlotSpec(listOf("dumbbell bicep curl"), "biceps", 3, 12, 60),
          ),
        ),
      )

      STRONGLIFTS_5X5 -> listOf(
        RoutineSpec(
          name = "5×5 Treino A",
          weekdays = listOf(1, 5),
          slots = listOf(
            SlotSpec(listOf("barbell full squat", "barbell squat"), "quads", 5, 5, 180),
            SlotSpec(listOf("barbell bench press"), "pectorals", 5, 5, 180),
            SlotSpec(listOf("barbell bent over row"), "upper back", 5, 5, 180),
          ),
        ),
        RoutineSpec(
          name = "5×5 Treino B",
          weekdays = listOf(3),
          slots = listOf(
            SlotSpec(listOf("barbell full squat", "barbell squat"), "quads", 5, 5, 180),
            SlotSpec(listOf("barbell standing military press", "barbell overhead press", "shoulder press"), "shoulders", 5, 5, 180),
            SlotSpec(listOf("barbell deadlift"), "hamstrings", 1, 5, 240),
          ),
        ),
      )
    }

    return specs.mapIndexed { rIdx, spec ->
      val rid = "tpl_${name.lowercase()}_${rIdx}_${UUID.randomUUID().toString().take(4)}"
      val resolved = spec.slots.mapIndexedNotNull { eIdx, slot ->
        val ex = resolveCatalogExercise(catalog, slot.keywords, slot.fallbackTarget) ?: return@mapIndexedNotNull null
        RoutineExercise(
          routineId = rid,
          exerciseId = ex.id,
          orderIndex = eIdx,
          sets = slot.sets,
          reps = slot.reps,
          restSec = slot.restSec,
          trackingMode = TrackingMode.REPS,
          secondaryUnit = "Kg",
          plannedSets = List(slot.sets) { PlannedSet(reps = slot.reps) },
          supersetGroupId = slot.supersetGroup,
        )
      }
      Routine(
        id = rid,
        name = spec.name,
        weekdays = spec.weekdays,
        exercises = resolved,
        rotationOrder = rIdx,
      )
    }
  }

  private fun resolveCatalogExercise(
    catalog: List<Exercise>,
    keywords: List<String>,
    fallbackTarget: String,
  ): Exercise? {
    if (catalog.isEmpty()) return null
    for (kw in keywords) {
      val q = kw.lowercase()
      val exact = catalog.firstOrNull { it.nameEn.equals(q, ignoreCase = true) || it.name.equals(q, ignoreCase = true) }
      if (exact != null) return exact
      val contains = catalog.firstOrNull { it.nameEn.lowercase().contains(q) || it.name.lowercase().contains(q) }
      if (contains != null) return contains
    }
    return catalog.firstOrNull { it.target.equals(fallbackTarget, ignoreCase = true) } ?: catalog.firstOrNull()
  }
}
