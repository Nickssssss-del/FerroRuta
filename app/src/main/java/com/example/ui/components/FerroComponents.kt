package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.model.CargoVehicle
import com.example.data.model.DeliveryOrder
import com.example.data.model.DeliveryPriority
import com.example.data.model.DeliveryStatus
import com.example.data.model.VehicleStatus
import com.example.ui.theme.FerroOrange
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberBg
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusCrimsonBg
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldBg
import com.example.ui.theme.StatusSky
import com.example.ui.theme.StatusSkyBg
import kotlin.math.roundToInt

@Composable
fun StatusBadge(
    text: String,
    accentColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = containerColor,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

fun vehicleStatusColors(status: VehicleStatus): Pair<Color, Color> = when (status) {
    VehicleStatus.EN_RUTA -> StatusSky to StatusSkyBg
    VehicleStatus.CARGANDO -> StatusAmber to StatusAmberBg
    VehicleStatus.DISPONIBLE -> StatusEmerald to StatusEmeraldBg
    VehicleStatus.MANTENIMIENTO -> StatusCrimson to StatusCrimsonBg
}

fun deliveryStatusColors(status: DeliveryStatus): Pair<Color, Color> = when (status) {
    DeliveryStatus.PENDIENTE -> Color(0xFF94A3B8) to Color(0xFF1E242C)
    DeliveryStatus.CARGANDO -> StatusAmber to StatusAmberBg
    DeliveryStatus.EN_RUTA -> StatusSky to StatusSkyBg
    DeliveryStatus.PROXIMO -> FerroOrange to Color(0xFF3E1D08)
    DeliveryStatus.ENTREGADO -> StatusEmerald to StatusEmeraldBg
    DeliveryStatus.INCIDENCIA -> StatusCrimson to StatusCrimsonBg
}

fun priorityColors(priority: DeliveryPriority): Pair<Color, Color> = when (priority) {
    DeliveryPriority.URGENTE -> StatusCrimson to StatusCrimsonBg
    DeliveryPriority.OBRA -> FerroOrange to Color(0xFF3E1D08)
    DeliveryPriority.NORMAL -> Color(0xFF9CA3AF) to Color(0xFF232933)
}

@Composable
fun KpiMetricCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color = FerroOrange,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun LiveFleetRadarMap(
    vehicles: List<CargoVehicle>,
    selectedVehicleId: String?,
    onSelectVehicle: (CargoVehicle) -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "radarPulse")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    val corridorColor = Color(0xFF475569).copy(alpha = 0.65f)
    val activeRouteColor = FerroOrange

    // Anchor destinations for visual route corridors from Central Depot
    val routeTargets = listOf(
        Offset(0.18f, 0.22f),
        Offset(0.82f, 0.24f),
        Offset(0.80f, 0.78f),
        Offset(0.22f, 0.76f)
    )

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF11161C),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
        ) {
            val widthPx = constraints.maxWidth.toFloat()
            val heightPx = constraints.maxHeight.toFloat()
            val depotNorm = Offset(0.50f, 0.50f)

            Canvas(modifier = Modifier.fillMaxSize()) {
                val stepX = size.width / 6f
                val stepY = size.height / 5f
                for (i in 1..5) {
                    drawLine(
                        color = gridColor,
                        start = Offset(stepX * i, 0f),
                        end = Offset(stepX * i, size.height),
                        strokeWidth = 1f
                    )
                }
                for (j in 1..4) {
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, stepY * j),
                        end = Offset(size.width, stepY * j),
                        strokeWidth = 1f
                    )
                }

                val depot = Offset(size.width * depotNorm.x, size.height * depotNorm.y)

                // Draw route corridors & progress segments
                routeTargets.forEachIndexed { idx, targetNorm ->
                    val target = Offset(size.width * targetNorm.x, size.height * targetNorm.y)
                    val ctrl = Offset(
                        (depot.x + target.x) / 2f + if (idx % 2 == 0) 26f else -26f,
                        (depot.y + target.y) / 2f - 18f
                    )
                    val path = Path().apply {
                        moveTo(depot.x, depot.y)
                        quadraticTo(ctrl.x, ctrl.y, target.x, target.y)
                    }
                    drawPath(
                        path = path,
                        color = corridorColor,
                        style = Stroke(
                            width = 4f,
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
                        )
                    )
                    // Zone endpoint node
                    drawCircle(
                        color = Color(0xFF64748B),
                        radius = 7f,
                        center = target
                    )
                }

                // Draw active route highlights for vehicles
                vehicles.forEachIndexed { index, vehicle ->
                    val targetNorm = routeTargets[index % routeTargets.size]
                    val target = Offset(size.width * targetNorm.x, size.height * targetNorm.y)
                    val t = vehicle.routeProgress.toFloat().coerceIn(0f, 1f)
                    val vx = depot.x + (target.x - depot.x) * t
                    val vy = depot.y + (target.y - depot.y) * t
                    drawLine(
                        color = if (vehicle.id == selectedVehicleId) activeRouteColor else StatusSky.copy(alpha = 0.7f),
                        start = depot,
                        end = Offset(vx, vy),
                        strokeWidth = if (vehicle.id == selectedVehicleId) 6f else 4f,
                        cap = StrokeCap.Round
                    )
                }

                // Central Depot radar ring
                drawCircle(
                    color = FerroOrange.copy(alpha = 0.14f * pulse),
                    radius = 36f,
                    center = depot
                )
            }

            // Depot center badge
            Surface(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (widthPx * depotNorm.x).roundToInt() - 48,
                            (heightPx * depotNorm.y).roundToInt() - 48
                        )
                    }
                    .size(34.dp),
                shape = CircleShape,
                color = FerroOrange,
                border = BorderStroke(2.dp, Color.White)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Store,
                        contentDescription = "Ferretería Central",
                        tint = Color(0xFF140900),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Interactive Vehicle Markers
            vehicles.forEachIndexed { index, vehicle ->
                val targetNorm = routeTargets[index % routeTargets.size]
                val t = vehicle.routeProgress.toFloat().coerceIn(0.05f, 0.98f)
                val posX = depotNorm.x + (targetNorm.x - depotNorm.x) * t
                val posY = depotNorm.y + (targetNorm.y - depotNorm.y) * t
                val isSelected = vehicle.id == selectedVehicleId
                val (badgeColor, _) = vehicleStatusColors(vehicle.parsedStatus)

                Surface(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (widthPx * posX).roundToInt() - 62,
                                (heightPx * posY).roundToInt() - 34
                            )
                        }
                        .clickable { onSelectVehicle(vehicle) }
                        .testTag("map_vehicle_${vehicle.code}"),
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) FerroOrange else Color(0xFF1E252E),
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) Color.White else badgeColor
                    ),
                    shadowElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocalShipping,
                            contentDescription = vehicle.code,
                            tint = if (isSelected) Color(0xFF140900) else badgeColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = vehicle.code,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) Color(0xFF140900) else Color.White
                        )
                    }
                }
            }

            // Map Header Overlay
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xCC171B21),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(StatusEmerald)
                        )
                        Text(
                            text = "RADAR DE RUTAS EN VIVO",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xCC171B21)
                ) {
                    Text(
                        text = "${vehicles.count { it.parsedStatus == VehicleStatus.EN_RUTA }} activas",
                        style = MaterialTheme.typography.labelSmall,
                        color = FerroOrange,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun DeliveryBreakdownChart(
    deliveries: List<DeliveryOrder>,
    modifier: Modifier = Modifier
) {
    val statuses = listOf(
        DeliveryStatus.PENDIENTE,
        DeliveryStatus.CARGANDO,
        DeliveryStatus.EN_RUTA,
        DeliveryStatus.PROXIMO,
        DeliveryStatus.ENTREGADO,
        DeliveryStatus.INCIDENCIA
    )
    val total = deliveries.size.coerceAtLeast(1)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Distribución de Entregas",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            statuses.forEach { status ->
                val count = deliveries.count { it.parsedStatus == status }
                val ratio = count.toFloat() / total.toFloat()
                val (barColor, _) = deliveryStatusColors(status)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = status.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "$count",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                    ) {
                        drawRoundRect(
                            color = Color(0xFF262D38),
                            cornerRadius = CornerRadius(8f, 8f),
                            size = size
                        )
                        if (ratio > 0f) {
                            drawRoundRect(
                                color = barColor,
                                cornerRadius = CornerRadius(8f, 8f),
                                size = Size(size.width * ratio, size.height)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyOperationsBanner(
    title: String,
    description: String,
    primaryButtonLabel: String,
    onPrimaryClick: () -> Unit,
    onSeedClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.size(52.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.LocalShipping,
                        contentDescription = null,
                        tint = FerroOrange,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onPrimaryClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(primaryButtonLabel)
                }
                if (onSeedClick != null) {
                    OutlinedButton(
                        onClick = onSeedClick,
                        modifier = Modifier.testTag("seed_demo_data_button")
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Cargar plantilla")
                    }
                }
            }
        }
    }
}
