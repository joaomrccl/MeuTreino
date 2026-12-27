package com.meutreino.ui.components

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.meutreino.data.AnatomicalMuscle
import com.meutreino.data.OpenGymPlanParser
import com.meutreino.ui.theme.OgAccent
import com.meutreino.ui.theme.OgAnatomicalRed
import com.meutreino.ui.theme.OgAnatomicalRedSoft
import com.meutreino.ui.theme.OgBgElevated
import com.meutreino.ui.theme.OgLabel
import com.meutreino.ui.theme.OgLabel2
import com.meutreino.ui.theme.OgLabel3
import com.meutreino.ui.theme.OgOnAccent
import com.meutreino.ui.theme.OgSurface
import com.meutreino.ui.theme.OgSurface2
import com.meutreino.ui.theme.OgSurface3
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable
private data class BodyViewDto(
  val vb: String,
  val p: Map<String, List<String>>,
)

@Serializable
private data class MaleBodyGeometryDto(
  val front: BodyViewDto,
  val back: BodyViewDto,
)

private data class ParsedBodyView(
  val minX: Float,
  val minY: Float,
  val width: Float,
  val height: Float,
  val pathsBySlug: Map<String, List<Path>>,
  val chestBounds: Rect?,
)

private data class ParsedBodyGeometry(
  val front: ParsedBodyView,
  val back: ParsedBodyView,
)

private val INERT_SLUGS = setOf("head", "hair", "hands", "feet", "knees", "ankles")

object BodyGeometryCache {
  suspend fun preload(context: Context) {
    withContext(Dispatchers.IO) {
      loadBodyGeometrySync(context)
    }
  }
}

@Volatile
private var cachedBodyGeometry: ParsedBodyGeometry? = null

private fun loadBodyGeometrySync(context: Context): ParsedBodyGeometry {
  cachedBodyGeometry?.let { return it }
  synchronized(BodyGeometryCache) {
    cachedBodyGeometry?.let { return it }
    val raw = context.assets.open("body_geometry.json").bufferedReader().use { it.readText() }
    val dto = OpenGymPlanParser.json.decodeFromString<MaleBodyGeometryDto>(raw)
    val parsed = ParsedBodyGeometry(
      front = parseBodyView(dto.front),
      back = parseBodyView(dto.back),
    )
    cachedBodyGeometry = parsed
    return parsed
  }
}

private fun parseBodyView(dto: BodyViewDto): ParsedBodyView {
  val nums = dto.vb.trim().split(Regex("\\s+")).mapNotNull { it.toFloatOrNull() }
  val minX = nums.getOrElse(0) { 0f }
  val minY = nums.getOrElse(1) { 0f }
  val width = nums.getOrElse(2) { 727f }
  val height = nums.getOrElse(3) { 1280f }
  val map = dto.p.mapValues { (_, list) ->
    list.mapNotNull { d ->
      runCatching { PathParser().parsePathString(d).toPath() }.getOrNull()
    }
  }
  val chestPaths = map["chest"].orEmpty()
  val chestBounds = if (chestPaths.isNotEmpty()) {
    var l = Float.MAX_VALUE
    var t = Float.MAX_VALUE
    var r = Float.MIN_VALUE
    var b = Float.MIN_VALUE
    chestPaths.forEach { p ->
      val rect = p.getBounds()
      if (rect.left < l) l = rect.left
      if (rect.top < t) t = rect.top
      if (rect.right > r) r = rect.right
      if (rect.bottom > b) b = rect.bottom
    }
    Rect(l, t, r, b)
  } else null
  return ParsedBodyView(minX, minY, width, height, map, chestBounds)
}

@Composable
fun AnatomicalBodyMap(
  selectedMuscles: Set<AnatomicalMuscle>,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var geometry by remember { mutableStateOf(cachedBodyGeometry) }

  LaunchedEffect(Unit) {
    if (geometry == null) {
      geometry = withContext(Dispatchers.IO) { loadBodyGeometrySync(context) }
    }
  }

  val activeSlugs = remember(selectedMuscles) {
    selectedMuscles.flatMap { it.bodySlugs }.toSet()
  }
  val hasUpperChest = AnatomicalMuscle.UPPER_CHEST in selectedMuscles
  val hasLowerChest = AnatomicalMuscle.MID_LOWER_CHEST in selectedMuscles

  Row(
    modifier = modifier.height(178.dp),
    horizontalArrangement = Arrangement.spacedBy(2.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    val g = geometry
    if (g != null) {
      BodyViewCanvas(
        view = g.front,
        activeSlugs = activeSlugs,
        upperChestActive = hasUpperChest,
        lowerChestActive = hasLowerChest,
        modifier = Modifier.weight(1f).height(178.dp),
      )
      BodyViewCanvas(
        view = g.back,
        activeSlugs = activeSlugs,
        upperChestActive = false,
        lowerChestActive = false,
        modifier = Modifier.weight(1f).height(178.dp),
      )
    }
  }
}

@Composable
private fun BodyViewCanvas(
  view: ParsedBodyView,
  activeSlugs: Set<String>,
  upperChestActive: Boolean,
  lowerChestActive: Boolean,
  modifier: Modifier = Modifier,
) {
  val silhouetteBase = Color(0xFF71717A)
  val muscleNeutral = Color(0xFFD4D4D8)
  val subtleStroke = Color(0x5518181B)

  Canvas(modifier = modifier) {
    val scale = minOf(size.width / view.width, size.height / view.height)
    val dx = (size.width - view.width * scale) / 2f - view.minX * scale
    val dy = (size.height - view.height * scale) / 2f - view.minY * scale

    withTransform({
      translate(dx, dy)
      scale(scale, scale, pivot = Offset.Zero)
    }) {
      // Inert body parts
      for (slug in INERT_SLUGS) {
        view.pathsBySlug[slug]?.forEach { path ->
          drawPath(path, color = silhouetteBase)
        }
      }

      // Muscle regions
      for ((slug, paths) in view.pathsBySlug) {
        if (slug in INERT_SLUGS) continue

        if (slug == "chest" && view.chestBounds != null && (upperChestActive xor lowerChestActive)) {
          // Highlight only upper or mid/lower half of pectorals cleanly
          val cb = view.chestBounds
          val splitY = cb.top + (cb.bottom - cb.top) * 0.45f
          paths.forEach { path ->
            drawPath(path, color = muscleNeutral)
            clipRect(
              left = cb.left - 10f,
              top = if (upperChestActive) cb.top - 10f else splitY,
              right = cb.right + 10f,
              bottom = if (upperChestActive) splitY else cb.bottom + 10f,
            ) {
              drawPath(path, color = OgAnatomicalRed)
            }
            drawPath(path, color = subtleStroke, style = Stroke(width = 1.1f))
          }
          continue
        }

        val isActive = slug in activeSlugs
        val fill = if (isActive) OgAnatomicalRed else muscleNeutral
        paths.forEach { path ->
          drawPath(path, color = fill)
          drawPath(path, color = subtleStroke, style = Stroke(width = 1.1f))
        }
      }
    }
  }
}

@Composable
fun AnatomicalHeatmapBodyMap(
  slugColors: Map<String, Color>,
  neutralColor: Color = Color(0xFF4A4A4F),
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var geometry by remember { mutableStateOf(cachedBodyGeometry) }

  LaunchedEffect(Unit) {
    if (geometry == null) {
      geometry = withContext(Dispatchers.IO) { loadBodyGeometrySync(context) }
    }
  }

  Row(
    modifier = modifier.height(210.dp),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    val g = geometry
    if (g != null) {
      HeatmapBodyViewCanvas(
        view = g.front,
        slugColors = slugColors,
        neutralColor = neutralColor,
        modifier = Modifier.weight(1f).height(210.dp),
      )
      HeatmapBodyViewCanvas(
        view = g.back,
        slugColors = slugColors,
        neutralColor = neutralColor,
        modifier = Modifier.weight(1f).height(210.dp),
      )
    }
  }
}

@Composable
private fun HeatmapBodyViewCanvas(
  view: ParsedBodyView,
  slugColors: Map<String, Color>,
  neutralColor: Color,
  modifier: Modifier = Modifier,
) {
  val silhouetteBase = Color(0xFF3A3A3E)
  val subtleStroke = Color(0x66121214)

  Canvas(modifier = modifier) {
    val scale = minOf(size.width / view.width, size.height / view.height)
    val dx = (size.width - view.width * scale) / 2f - view.minX * scale
    val dy = (size.height - view.height * scale) / 2f - view.minY * scale

    withTransform({
      translate(dx, dy)
      scale(scale, scale, pivot = Offset.Zero)
    }) {
      for (slug in INERT_SLUGS) {
        view.pathsBySlug[slug]?.forEach { path ->
          drawPath(path, color = silhouetteBase)
        }
      }
      for ((slug, paths) in view.pathsBySlug) {
        if (slug in INERT_SLUGS) continue
        val fill = slugColors[slug] ?: neutralColor
        paths.forEach { path ->
          drawPath(path, color = fill)
          drawPath(path, color = subtleStroke, style = Stroke(width = 1.1f))
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MusclePickerBottomSheet(
  initialSelected: List<AnatomicalMuscle>,
  onDismiss: () -> Unit,
  onApply: (List<AnatomicalMuscle>) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var selected by remember(initialSelected) { mutableStateOf(initialSelected.toSet()) }
  var expandedRegions by remember { mutableStateOf(setOf<String>()) }

  val groupedRegions = remember { AnatomicalMuscle.regionsGrouped() }
  // Two independent columns so expanding a region on the left never creates gaps on the right
  val leftRegions = remember(groupedRegions) { groupedRegions.filterIndexed { idx, _ -> idx % 2 == 0 } }
  val rightRegions = remember(groupedRegions) { groupedRegions.filterIndexed { idx, _ -> idx % 2 == 1 } }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = OgBgElevated,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp)
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Top summary + anatomical male body map (front & back)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(16.dp))
          .background(OgSurface)
          .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(
          modifier = Modifier
            .weight(0.92f)
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow)),
          verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
          if (selected.isEmpty()) {
            Text(
              text = "Toque nos grupos abaixo para marcar os músculos",
              style = MaterialTheme.typography.bodySmall,
              color = OgLabel2,
            )
          } else {
            selected.take(6).forEach { muscle ->
              Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = muscle.labelPt,
                    style = MaterialTheme.typography.titleSmall,
                    color = OgLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                  )
                  Spacer(Modifier.width(6.dp))
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                      .size(20.dp)
                      .clip(RoundedCornerShape(5.dp))
                      .background(OgSurface2),
                  ) {
                    Text("P", style = MaterialTheme.typography.labelSmall, color = OgLabel2)
                  }
                }
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(4.5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(OgAnatomicalRed),
                )
              }
            }
          }
        }

        Spacer(Modifier.width(8.dp))

        AnatomicalBodyMap(
          selectedMuscles = selected,
          modifier = Modifier.weight(1.08f),
        )
      }

      // 2 independent columns with smooth expand/collapse
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f, fill = false)
          .verticalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          leftRegions.forEach { (regionName, muscles) ->
            RegionPickerCard(
              regionName = regionName,
              muscles = muscles,
              selected = selected,
              isExpanded = regionName in expandedRegions,
              onToggleExpand = {
                expandedRegions = if (regionName in expandedRegions) expandedRegions - regionName else expandedRegions + regionName
              },
              onToggleRegionAll = {
                val allIn = muscles.all { it in selected }
                selected = if (allIn || muscles.any { it in selected }) {
                  if (allIn) selected - muscles.toSet() else selected + muscles.toSet()
                } else {
                  selected + muscles.toSet()
                }
              },
              onToggleMuscle = { m ->
                selected = if (m in selected) selected - m else selected + m
              },
            )
          }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          rightRegions.forEach { (regionName, muscles) ->
            RegionPickerCard(
              regionName = regionName,
              muscles = muscles,
              selected = selected,
              isExpanded = regionName in expandedRegions,
              onToggleExpand = {
                expandedRegions = if (regionName in expandedRegions) expandedRegions - regionName else expandedRegions + regionName
              },
              onToggleRegionAll = {
                val allIn = muscles.all { it in selected }
                selected = if (allIn) selected - muscles.toSet() else selected + muscles.toSet()
              },
              onToggleMuscle = { m ->
                selected = if (m in selected) selected - m else selected + m
              },
            )
          }
        }
      }

      Button(
        onClick = { onApply(selected.toList()) },
        colors = ButtonDefaults.buttonColors(containerColor = OgAccent, contentColor = OgOnAccent),
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(vertical = 13.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text("Aplicar", style = MaterialTheme.typography.labelLarge)
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RegionPickerCard(
  regionName: String,
  muscles: List<AnatomicalMuscle>,
  selected: Set<AnatomicalMuscle>,
  isExpanded: Boolean,
  onToggleExpand: () -> Unit,
  onToggleRegionAll: () -> Unit,
  onToggleMuscle: (AnatomicalMuscle) -> Unit,
) {
  val isSingle = muscles.size == 1
  val selectedCount = muscles.count { it in selected }
  val allSelected = selectedCount == muscles.size && muscles.isNotEmpty()
  val partialSelected = selectedCount in 1 until muscles.size

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(14.dp))
      .background(OgSurface)
      .clickable {
        if (isSingle) onToggleMuscle(muscles.first()) else onToggleExpand()
      }
      .padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth(),
    ) {
      // Circle toggle: empty -> selects all in region; partial -> selects all; full -> clears all
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .size(22.dp)
          .clip(CircleShape)
          .background(if (selectedCount > 0) OgAnatomicalRed else Color.Transparent)
          .border(
            width = 1.dp,
            color = if (selectedCount > 0) OgAnatomicalRed else OgSurface3,
            shape = CircleShape,
          )
          .clickable {
            if (isSingle) onToggleMuscle(muscles.first()) else onToggleRegionAll()
          },
      ) {
        when {
          allSelected -> Icon(Icons.Default.Check, contentDescription = null, tint = OgLabel, modifier = Modifier.size(14.dp))
          partialSelected -> Icon(Icons.Default.Remove, contentDescription = null, tint = OgLabel, modifier = Modifier.size(14.dp))
        }
      }

      Spacer(Modifier.width(8.dp))

      val title = when {
        isSingle -> regionName
        selectedCount > 0 -> "$regionName ($selectedCount/${muscles.size})"
        else -> "$regionName (${muscles.size})"
      }
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = if (selectedCount > 0) OgAnatomicalRed else OgLabel,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )

      if (!isSingle) {
        Icon(
          imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
          contentDescription = null,
          tint = OgLabel2,
          modifier = Modifier.size(18.dp),
        )
      }
    }

    if (!isSingle && !isExpanded) {
      Text(
        text = muscles.joinToString(" · ") { it.labelPt },
        style = MaterialTheme.typography.labelSmall,
        color = OgLabel3,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    if (!isSingle) {
      AnimatedVisibility(
        visible = isExpanded,
        enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
        exit = shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut(),
      ) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          muscles.forEach { muscle ->
            val isSel = muscle in selected
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(if (isSel) OgAnatomicalRedSoft else OgSurface2)
                .border(
                  width = 0.75.dp,
                  color = if (isSel) OgAnatomicalRed else Color.Transparent,
                  shape = RoundedCornerShape(10.dp),
                )
                .clickable { onToggleMuscle(muscle) }
                .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
              Text(
                text = muscle.labelPt,
                style = MaterialTheme.typography.labelMedium,
                color = if (isSel) OgAnatomicalRed else OgLabel2,
              )
            }
          }
        }
      }
    }
  }
}
