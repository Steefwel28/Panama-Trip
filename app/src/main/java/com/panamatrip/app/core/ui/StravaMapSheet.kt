package com.panamatrip.app.core.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.panamatrip.app.core.designsystem.theme.Dimens
import com.panamatrip.app.core.designsystem.theme.LocalReducedMotion
import com.panamatrip.app.core.designsystem.theme.PanamaMotion
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Paradas naturales del visor de mapa continuo estilo Strava. */
enum class MapSheetDetent {
    COLLAPSED,
    BALANCED,
    EXPANDED,
}

/**
 * Controlador de altura continua para un mapa superior acoplado a una hoja
 * inferior deslizable (`nestedScroll` + drag handle directo).
 *
 * - Arrastrar hacia abajo expande el mapa progresivamente 1:1.
 * - Arrastrar hacia arriba contrae o colapsa el mapa antes de scrollear la hoja.
 * - Al soltar, asienta según posición y velocidad de fling respetando
 *   [LocalReducedMotion].
 */
@Stable
class StravaMapSheetState(
    initialDetent: MapSheetDetent,
    minHeightPx: Float,
    balancedHeightPx: Float,
    maxHeightPx: Float,
    private val reducedMotion: Boolean,
) {
    private var minPx by mutableFloatStateOf(minHeightPx.coerceAtLeast(1f))
    private var balancedPx by mutableFloatStateOf(balancedHeightPx.coerceIn(minPx, maxHeightPx.coerceAtLeast(minPx)))
    private var maxPx by mutableFloatStateOf(maxHeightPx.coerceAtLeast(balancedPx))

    private val heightAnimatable = Animatable(heightFor(initialDetent))

    var settledDetent by mutableStateOf(initialDetent)
        private set

    val currentHeightPx: Float
        get() = heightAnimatable.value

    val isMapExpanded: Boolean
        get() = currentHeightPx >= (balancedPx + maxPx) * 0.5f

    suspend fun updateBounds(
        minHeightPx: Float,
        balancedHeightPx: Float,
        maxHeightPx: Float,
    ) {
        val safeMin = minHeightPx.coerceAtLeast(1f)
        val safeMax = maxHeightPx.coerceAtLeast(safeMin)
        val safeBalanced = balancedHeightPx.coerceIn(safeMin, safeMax)
        val changed = abs(safeMin - minPx) > 1f ||
            abs(safeBalanced - balancedPx) > 1f ||
            abs(safeMax - maxPx) > 1f
        minPx = safeMin
        balancedPx = safeBalanced
        maxPx = safeMax
        if (changed) {
            heightAnimatable.snapTo(heightFor(settledDetent))
        }
    }

    /**
     * Aplica un desplazamiento vertical en píxeles y devuelve cuánto consumió
     * realmente el mapa (0f si ya está en su tope mínimo o máximo).
     */
    suspend fun dragBy(deltaY: Float): Float {
        if (deltaY == 0f) return 0f
        val previous = heightAnimatable.value
        val next = (previous + deltaY).coerceIn(minPx, maxPx)
        val consumed = next - previous
        if (abs(consumed) > 0.01f) {
            heightAnimatable.snapTo(next)
        }
        return consumed
    }

    /** Asienta en la parada correspondiente según posición actual y fling. */
    suspend fun settle(velocityY: Float): MapSheetDetent {
        val target = resolveTargetDetent(
            currentPx = heightAnimatable.value,
            minPx = minPx,
            balancedPx = balancedPx,
            maxPx = maxPx,
            velocityY = velocityY,
        )
        val targetPx = heightFor(target)
        settledDetent = target
        if (reducedMotion) {
            heightAnimatable.snapTo(targetPx)
        } else {
            heightAnimatable.animateTo(
                targetValue = targetPx,
                animationSpec = PanamaMotion.spatial(reducedMotion = false),
            )
        }
        return target
    }

    fun heightFor(detent: MapSheetDetent): Float = when (detent) {
        MapSheetDetent.COLLAPSED -> minPx
        MapSheetDetent.BALANCED -> balancedPx
        MapSheetDetent.EXPANDED -> maxPx
    }

    fun createNestedScrollConnection(
        scope: CoroutineScope,
        onDetentSettled: (MapSheetDetent) -> Unit = {},
    ): NestedScrollConnection = object : NestedScrollConnection {

        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            val deltaY = available.y
            // Al subir el dedo (deltaY < 0), primero contraemos el mapa hasta su mínimo.
            if (deltaY < 0f && currentHeightPx > minPx + 0.5f) {
                val target = (currentHeightPx + deltaY).coerceIn(minPx, maxPx)
                val consumedY = target - currentHeightPx
                scope.launch { heightAnimatable.snapTo(target) }
                return Offset(0f, consumedY)
            }
            return Offset.Zero
        }

        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource,
        ): Offset {
            val deltaY = available.y
            // Al bajar el dedo (deltaY > 0) cuando la lista ya llegó arriba, expandimos el mapa.
            if (deltaY > 0f && currentHeightPx < maxPx - 0.5f) {
                val target = (currentHeightPx + deltaY).coerceIn(minPx, maxPx)
                val consumedY = target - currentHeightPx
                scope.launch { heightAnimatable.snapTo(target) }
                return Offset(0f, consumedY)
            }
            return Offset.Zero
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
            val midTransition = abs(currentHeightPx - minPx) > 2f &&
                abs(currentHeightPx - balancedPx) > 2f &&
                abs(currentHeightPx - maxPx) > 2f
            val draggingUpToCollapse = available.y < -FLING_VELOCITY_THRESHOLD && currentHeightPx > minPx + 2f
            val draggingDownToExpand = available.y > FLING_VELOCITY_THRESHOLD && currentHeightPx < maxPx - 2f
            if (midTransition || draggingUpToCollapse || draggingDownToExpand) {
                val previous = settledDetent
                val next = settle(available.y)
                if (next != previous) onDetentSettled(next)
                return if (midTransition || draggingUpToCollapse) {
                    Velocity(0f, available.y)
                } else {
                    Velocity.Zero
                }
            }
            return Velocity.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            val atRest = abs(currentHeightPx - minPx) <= 2f ||
                abs(currentHeightPx - balancedPx) <= 2f ||
                abs(currentHeightPx - maxPx) <= 2f
            if (!atRest) {
                val previous = settledDetent
                val next = settle(available.y)
                if (next != previous) onDetentSettled(next)
            }
            return Velocity.Zero
        }
    }

    companion object {
        const val FLING_VELOCITY_THRESHOLD = 450f

        /** Política pura de parada objetivo según posición y velocidad de fling. */
        fun resolveTargetDetent(
            currentPx: Float,
            minPx: Float,
            balancedPx: Float,
            maxPx: Float,
            velocityY: Float,
        ): MapSheetDetent {
            if (velocityY > FLING_VELOCITY_THRESHOLD) {
                return if (currentPx < balancedPx - (balancedPx - minPx) * 0.25f) {
                    MapSheetDetent.BALANCED
                } else {
                    MapSheetDetent.EXPANDED
                }
            }
            if (velocityY < -FLING_VELOCITY_THRESHOLD) {
                return if (currentPx > balancedPx + (maxPx - balancedPx) * 0.25f) {
                    MapSheetDetent.BALANCED
                } else {
                    MapSheetDetent.COLLAPSED
                }
            }
            val distCollapsed = abs(currentPx - minPx)
            val distBalanced = abs(currentPx - balancedPx)
            val distExpanded = abs(currentPx - maxPx)
            return when {
                distExpanded <= distBalanced && distExpanded <= distCollapsed -> MapSheetDetent.EXPANDED
                distCollapsed <= distBalanced -> MapSheetDetent.COLLAPSED
                else -> MapSheetDetent.BALANCED
            }
        }
    }
}

@Composable
fun rememberStravaMapSheetState(
    key: Any?,
    minHeightPx: Float,
    balancedHeightPx: Float,
    maxHeightPx: Float,
    initialDetent: MapSheetDetent = MapSheetDetent.BALANCED,
): StravaMapSheetState {
    val reducedMotion = LocalReducedMotion.current
    val state = remember(key, reducedMotion) {
        StravaMapSheetState(
            initialDetent = initialDetent,
            minHeightPx = minHeightPx,
            balancedHeightPx = balancedHeightPx,
            maxHeightPx = maxHeightPx,
            reducedMotion = reducedMotion,
        )
    }
    LaunchedEffect(state, minHeightPx, balancedHeightPx, maxHeightPx) {
        state.updateBounds(minHeightPx, balancedHeightPx, maxHeightPx)
    }
    return state
}

/**
 * Barra de agarre continua estilo Strava sin botones de expandir/contraer:
 * responde 1:1 al arrastre vertical con target táctil >= 48 dp y asienta por fling.
 */
@Composable
fun StravaDragHandle(
    state: StravaMapSheetState,
    contentDescriptionText: String,
    onDetentSettled: (MapSheetDetent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val draggableState = rememberDraggableState { deltaY ->
        scope.launch { state.dragBy(deltaY) }
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Dimens.minimumTouchTarget)
            .semantics { contentDescription = contentDescriptionText }
            .draggable(
                state = draggableState,
                orientation = Orientation.Vertical,
                onDragStopped = { velocity ->
                    scope.launch {
                        val previous = state.settledDetent
                        val next = state.settle(velocity)
                        if (next != previous) onDetentSettled(next)
                    }
                },
            )
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(44.dp)
                .height(5.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.outlineVariant),
        )
    }
}
