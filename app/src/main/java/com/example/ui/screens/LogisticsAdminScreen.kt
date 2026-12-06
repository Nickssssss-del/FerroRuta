package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CargoVehicle
import com.example.data.model.CustomerNotification
import com.example.data.model.DeliveryOrder
import com.example.data.model.DeliveryStatus
import com.example.data.model.InventoryItem
import com.example.data.model.LogisticsSettings
import com.example.data.model.NotificationChannelType
import com.example.data.model.UiState
import com.example.data.model.VehicleStatus
import com.example.ui.components.DeliveryBreakdownChart
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.deliveryStatusColors
import com.example.ui.theme.FerroOrange
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldBg
import com.example.ui.theme.StatusSky
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun LogisticsAdminScreen(
    userEmail: String?,
    userName: String?,
    vehiclesState: UiState<List<CargoVehicle>>,
    deliveriesState: UiState<List<DeliveryOrder>>,
    inventoryState: UiState<List<InventoryItem>>,
    notificationsState: UiState<List<CustomerNotification>>,
    settings: LogisticsSettings,
    isDarkTheme: Boolean,
    isWideLayout: Boolean,
    onToggleTheme: (Boolean) -> Unit,
    onSaveSettings: (LogisticsSettings) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vehicles = (vehiclesState as? UiState.Success)?.data.orEmpty()
    val deliveries = (deliveriesState as? UiState.Success)?.data.orEmpty()
    val inventory = (inventoryState as? UiState.Success)?.data.orEmpty()
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()

    val deliveredCount = deliveries.count { it.parsedStatus == DeliveryStatus.ENTREGADO }
    val completionPct = if (deliveries.isNotEmpty()) (deliveredCount * 100) / deliveries.size else 0
    val lowStockCount = inventory.count { it.needsRestock }
    val activeUnits = vehicles.count { it.parsedStatus == VehicleStatus.EN_RUTA }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Panel Logístico y Notificaciones",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = settings.depotName,
                        style = MaterialTheme.typography.bodySmall,
                        color = FerroOrange
                    )
                }
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier.testTag("sign_out_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Salir")
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiMetricCard(
                        title = "Flota Activa",
                        value = "$activeUnits / ${vehicles.size}",
                        subtitle = "Unidades en ruta",
                        icon = Icons.Filled.LocalShipping,
                        accentColor = StatusSky,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        title = "Cumplimiento",
                        value = "$completionPct%",
                        subtitle = "$deliveredCount de ${deliveries.size} entregas",
                        icon = Icons.Filled.CheckCircle,
                        accentColor = StatusEmerald,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiMetricCard(
                        title = "Alertas Stock",
                        value = "$lowStockCount",
                        subtitle = "Materiales críticos",
                        icon = Icons.Filled.Warning,
                        accentColor = if (lowStockCount == 0) StatusEmerald else StatusCrimson,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        title = "Avisos Clientes",
                        value = "${notifications.size}",
                        subtitle = "Canal ${settings.parsedChannel.name}",
                        icon = Icons.Filled.NotificationsActive,
                        accentColor = FerroOrange,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (isWideLayout) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    DeliveryBreakdownChart(
                        deliveries = deliveries,
                        modifier = Modifier.weight(1f)
                    )
                    NotificationAutomationPanel(
                        settings = settings,
                        isDarkTheme = isDarkTheme,
                        userEmail = userEmail,
                        userName = userName,
                        onToggleTheme = onToggleTheme,
                        onSaveSettings = onSaveSettings,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            item {
                DeliveryBreakdownChart(deliveries = deliveries, modifier = Modifier.fillMaxWidth())
            }
            item {
                NotificationAutomationPanel(
                    settings = settings,
                    isDarkTheme = isDarkTheme,
                    userEmail = userEmail,
                    userName = userName,
                    onToggleTheme = onToggleTheme,
                    onSaveSettings = onSaveSettings,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            Text(
                text = "Historial de Notificaciones Automáticas (${notifications.size})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        if (notifications.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Text(
                        text = "Las notificaciones enviadas automáticamente al despachar o completar pedidos aparecerán aquí.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(notifications, key = { it.id }) { notification ->
                NotificationLogCard(notification = notification)
            }
        }
    }
}

@Composable
private fun NotificationAutomationPanel(
    settings: LogisticsSettings,
    isDarkTheme: Boolean,
    userEmail: String?,
    userName: String?,
    onToggleTheme: (Boolean) -> Unit,
    onSaveSettings: (LogisticsSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Reglas de Notificación Automática",
                style = MaterialTheme.typography.titleMedium
            )

            SettingSwitchRow(
                label = "Al asignar o salir a ruta",
                checked = settings.autoNotifyDispatch,
                onCheckedChange = { onSaveSettings(settings.copy(autoNotifyDispatch = it)) }
            )
            SettingSwitchRow(
                label = "Cuando unidad está próxima (<15 min)",
                checked = settings.autoNotifyNearby,
                onCheckedChange = { onSaveSettings(settings.copy(autoNotifyNearby = it)) }
            )
            SettingSwitchRow(
                label = "Confirmación de entrega completada",
                checked = settings.autoNotifyDelivered,
                onCheckedChange = { onSaveSettings(settings.copy(autoNotifyDelivered = it)) }
            )

            Text(
                text = "Canal predeterminado",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NotificationChannelType.entries.forEach { channel ->
                    FilterChip(
                        selected = settings.parsedChannel == channel,
                        onClick = { onSaveSettings(settings.copy(defaultChannel = channel.name)) },
                        label = { Text(channel.name) }
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.DarkMode, contentDescription = null, tint = FerroOrange, modifier = Modifier.size(18.dp))
                    Text("Tema Oscuro Industrial", style = MaterialTheme.typography.bodyMedium)
                }
                Switch(
                    checked = isDarkTheme,
                    onCheckedChange = onToggleTheme,
                    colors = SwitchDefaults.colors(checkedTrackColor = FerroOrange)
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Store, contentDescription = null, tint = FerroOrange, modifier = Modifier.size(18.dp))
                    Column {
                        Text(
                            text = userName?.ifBlank { "Operador FerroRuta" } ?: "Operador FerroRuta",
                            style = MaterialTheme.typography.titleSmall
                        )
                        if (!userEmail.isNullOrBlank()) {
                            Text(
                                text = userEmail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = FerroOrange)
        )
    }
}

@Composable
private fun NotificationLogCard(notification: CustomerNotification) {
    val (statusColor, statusBg) = deliveryStatusColors(notification.parsedStatus)
    val dateFormatter = SimpleDateFormat("HH:mm • dd/MM", Locale.getDefault())
    val timeText = notification.createdAt?.toDate()?.let { dateFormatter.format(it) } ?: "Reciente"

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = notification.orderCode,
                        style = MaterialTheme.typography.labelMedium,
                        color = FerroOrange,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = notification.customerName,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusBadge(
                    text = notification.parsedChannel.name,
                    accentColor = StatusEmerald,
                    containerColor = StatusEmeraldBg
                )
            }

            Text(
                text = notification.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusBadge(
                    text = notification.parsedStatus.label,
                    accentColor = statusColor,
                    containerColor = statusBg
                )
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
