package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CargoVehicle
import com.example.data.model.DeliveryOrder
import com.example.data.model.DeliveryPriority
import com.example.data.model.DeliveryStatus
import com.example.data.model.NotificationChannelType
import com.example.data.model.UiState
import com.example.service.NotificationHelper
import com.example.ui.components.EmptyOperationsBanner
import com.example.ui.components.StatusBadge
import com.example.ui.components.deliveryStatusColors
import com.example.ui.components.priorityColors
import com.example.ui.theme.FerroOrange
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald

@Composable
fun DeliveriesScreen(
    deliveriesState: UiState<List<DeliveryOrder>>,
    vehiclesState: UiState<List<CargoVehicle>>,
    isWideLayout: Boolean,
    onCreateDelivery: (DeliveryOrder) -> Unit,
    onUpdateStatus: (DeliveryOrder, DeliveryStatus) -> Unit,
    onAssignVehicle: (DeliveryOrder, CargoVehicle) -> Unit,
    onNotifyCustomer: (DeliveryOrder, NotificationChannelType) -> Unit,
    onDeleteDelivery: (String) -> Unit,
    onSeedDemo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<DeliveryStatus?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var assignTargetOrder by remember { mutableStateOf<DeliveryOrder?>(null) }
    var selectedOrder by remember { mutableStateOf<DeliveryOrder?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    val ensureNotifyPermission = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationHelper.hasNotificationPermission(context)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    when (deliveriesState) {
        is UiState.Loading -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = FerroOrange)
            }
        }
        is UiState.Error -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(deliveriesState.message, color = MaterialTheme.colorScheme.error)
            }
        }
        is UiState.Success -> {
            val allDeliveries = deliveriesState.data
            val vehicles = (vehiclesState as? UiState.Success)?.data.orEmpty()
            val filtered = allDeliveries.filter { order ->
                val matchesStatus = statusFilter == null || order.parsedStatus == statusFilter
                val q = searchQuery.trim().lowercase()
                val matchesQuery = q.isEmpty() ||
                    order.orderCode.lowercase().contains(q) ||
                    order.customerName.lowercase().contains(q) ||
                    order.zone.lowercase().contains(q)
                matchesStatus && matchesQuery
            }

            if (allDeliveries.isEmpty()) {
                Box(
                    modifier = modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyOperationsBanner(
                        title = "Sin entregas programadas",
                        description = "Crea pedidos de ferretería para asignar unidades, seguir su avance y enviar notificaciones automáticas al cliente.",
                        primaryButtonLabel = "Nueva entrega",
                        onPrimaryClick = {
                            ensureNotifyPermission()
                            showCreateDialog = true
                        },
                        onSeedClick = onSeedDemo
                    )
                }
            } else {
                val activeSelected = filtered.firstOrNull { it.id == selectedOrder?.id } ?: filtered.firstOrNull()
                if (isWideLayout) {
                    Row(
                        modifier = modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column(modifier = Modifier.weight(1.1f)) {
                            DeliveriesFilterHeader(
                                totalCount = allDeliveries.size,
                                searchQuery = searchQuery,
                                onSearchChange = { searchQuery = it },
                                statusFilter = statusFilter,
                                onFilterChange = { statusFilter = it },
                                onNewDelivery = {
                                    ensureNotifyPermission()
                                    showCreateDialog = true
                                }
                            )
                            Spacer(Modifier.height(10.dp))
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = 84.dp)
                            ) {
                                items(filtered, key = { it.id }) { order ->
                                    DeliveryOrderCard(
                                        order = order,
                                        isSelected = order.id == activeSelected?.id,
                                        onSelect = { selectedOrder = order },
                                        onAdvanceStatus = { next ->
                                            ensureNotifyPermission()
                                            onUpdateStatus(order, next)
                                        },
                                        onOpenAssign = { assignTargetOrder = order },
                                        onNotifyClick = {
                                            ensureNotifyPermission()
                                            onNotifyCustomer(order, NotificationChannelType.WHATSAPP)
                                        },
                                        onShareClick = {
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(
                                                    Intent.EXTRA_TEXT,
                                                    "FerroRuta • Pedido ${order.orderCode} para ${order.customerName}: ${order.parsedStatus.label}. Unidad ${order.assignedVehicleCode.ifBlank { "Por asignar" }}, ETA ${order.etaMinutes} min."
                                                )
                                            }
                                            context.startActivity(Intent.createChooser(shareIntent, "Compartir seguimiento"))
                                        },
                                        onDelete = { onDeleteDelivery(order.id) }
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(0.9f)) {
                            if (activeSelected != null) {
                                DeliveryWorkflowInspector(
                                    order = activeSelected,
                                    onUpdateStatus = { next ->
                                        ensureNotifyPermission()
                                        onUpdateStatus(activeSelected, next)
                                    },
                                    onNotifyChannel = { ch ->
                                        ensureNotifyPermission()
                                        onNotifyCustomer(activeSelected, ch)
                                    },
                                    onAssignClick = { assignTargetOrder = activeSelected }
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            DeliveriesFilterHeader(
                                totalCount = allDeliveries.size,
                                searchQuery = searchQuery,
                                onSearchChange = { searchQuery = it },
                                statusFilter = statusFilter,
                                onFilterChange = { statusFilter = it },
                                onNewDelivery = {
                                    ensureNotifyPermission()
                                    showCreateDialog = true
                                }
                            )
                        }
                        items(filtered, key = { it.id }) { order ->
                            DeliveryOrderCard(
                                order = order,
                                isSelected = false,
                                onSelect = { selectedOrder = order },
                                onAdvanceStatus = { next ->
                                    ensureNotifyPermission()
                                    onUpdateStatus(order, next)
                                },
                                onOpenAssign = { assignTargetOrder = order },
                                onNotifyClick = {
                                    ensureNotifyPermission()
                                    onNotifyCustomer(order, NotificationChannelType.WHATSAPP)
                                },
                                onShareClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "FerroRuta • Pedido ${order.orderCode} para ${order.customerName}: ${order.parsedStatus.label}. Unidad ${order.assignedVehicleCode.ifBlank { "Por asignar" }}, ETA ${order.etaMinutes} min."
                                        )
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Compartir seguimiento"))
                                },
                                onDelete = { onDeleteDelivery(order.id) }
                            )
                        }
                    }
                }
            }

            if (showCreateDialog) {
                CreateDeliveryDialog(
                    vehicles = vehicles,
                    onDismiss = { showCreateDialog = false },
                    onConfirm = { newOrder ->
                        onCreateDelivery(newOrder)
                        showCreateDialog = false
                    }
                )
            }

            assignTargetOrder?.let { target ->
                AssignVehicleDialog(
                    order = target,
                    vehicles = vehicles,
                    onDismiss = { assignTargetOrder = null },
                    onSelectVehicle = { vehicle ->
                        ensureNotifyPermission()
                        onAssignVehicle(target, vehicle)
                        assignTargetOrder = null
                    }
                )
            }
        }
    }
}

@Composable
private fun DeliveriesFilterHeader(
    totalCount: Int,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    statusFilter: DeliveryStatus?,
    onFilterChange: (DeliveryStatus?) -> Unit,
    onNewDelivery: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Gestión de Entregas",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "$totalCount pedidos con avisos automáticos",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = onNewDelivery,
                modifier = Modifier.testTag("add_delivery_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Entrega")
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            placeholder = { Text("Buscar por código, cliente o zona…") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = statusFilter == null,
                    onClick = { onFilterChange(null) },
                    label = { Text("Todas") }
                )
            }
            items(DeliveryStatus.entries) { status ->
                FilterChip(
                    selected = statusFilter == status,
                    onClick = { onFilterChange(if (statusFilter == status) null else status) },
                    label = { Text(status.label) }
                )
            }
        }
    }
}

@Composable
private fun DeliveryOrderCard(
    order: DeliveryOrder,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onAdvanceStatus: (DeliveryStatus) -> Unit,
    onOpenAssign: () -> Unit,
    onNotifyClick: () -> Unit,
    onShareClick: () -> Unit,
    onDelete: () -> Unit
) {
    val (statusColor, statusBg) = deliveryStatusColors(order.parsedStatus)
    val (prioColor, prioBg) = priorityColors(order.parsedPriority)
    val nextAction: Pair<String, DeliveryStatus>? = when (order.parsedStatus) {
        DeliveryStatus.PENDIENTE -> "Iniciar Carga" to DeliveryStatus.CARGANDO
        DeliveryStatus.CARGANDO -> "Salir a Ruta" to DeliveryStatus.EN_RUTA
        DeliveryStatus.EN_RUTA -> "Avisar Próximo" to DeliveryStatus.PROXIMO
        DeliveryStatus.PROXIMO -> "Confirmar Entrega" to DeliveryStatus.ENTREGADO
        DeliveryStatus.INCIDENCIA -> "Reanudar Ruta" to DeliveryStatus.EN_RUTA
        DeliveryStatus.ENTREGADO -> null
    }

    Surface(
        onClick = onSelect,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("delivery_card_${order.orderCode}"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) FerroOrange else MaterialTheme.colorScheme.outline
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                        text = order.orderCode,
                        style = MaterialTheme.typography.titleMedium,
                        color = FerroOrange,
                        fontWeight = FontWeight.Bold
                    )
                    StatusBadge(
                        text = order.parsedPriority.label,
                        accentColor = prioColor,
                        containerColor = prioBg
                    )
                }
                StatusBadge(
                    text = order.parsedStatus.label,
                    accentColor = statusColor,
                    containerColor = statusBg
                )
            }

            Text(
                text = order.customerName,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.Place, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = "${order.deliveryAddress} (${order.zone})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = order.itemsSummary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            LinearProgressIndicator(
                progress = { order.stopProgress.toFloat().coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = statusColor,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Filled.LocalShipping, contentDescription = null, modifier = Modifier.size(14.dp), tint = FerroOrange)
                        Text(
                            text = order.assignedVehicleCode.ifBlank { "Sin unidad" },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = if (order.parsedStatus == DeliveryStatus.ENTREGADO) "Entregado" else "${order.etaMinutes} min",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onNotifyClick) {
                        Icon(
                            Icons.Filled.NotificationsActive,
                            contentDescription = "Enviar aviso automático",
                            tint = FerroOrange,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onShareClick) {
                        Icon(
                            Icons.Filled.Share,
                            contentDescription = "Compartir seguimiento",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = "Eliminar pedido",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (order.parsedStatus != DeliveryStatus.ENTREGADO) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenAssign,
                        modifier = Modifier.weight(0.9f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = if (order.assignedVehicleId.isBlank()) "Asignar" else "Reasignar",
                            maxLines = 1
                        )
                    }
                    if (nextAction != null) {
                        Button(
                            onClick = { onAdvanceStatus(nextAction.second) },
                            modifier = Modifier
                                .weight(1.3f)
                                .testTag("advance_delivery_${order.orderCode}"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (nextAction.second == DeliveryStatus.ENTREGADO) StatusEmerald else MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text(nextAction.first, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = StatusEmerald, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Entrega cerrada y confirmada al cliente",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusEmerald
                    )
                }
            }
        }
    }
}

@Composable
private fun DeliveryWorkflowInspector(
    order: DeliveryOrder,
    onUpdateStatus: (DeliveryStatus) -> Unit,
    onNotifyChannel: (NotificationChannelType) -> Unit,
    onAssignClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Detalle y Aviso al Cliente",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${order.orderCode} • ${order.customerName}",
                style = MaterialTheme.typography.titleLarge,
                color = FerroOrange
            )
            Text(
                text = "Tel: ${order.customerPhone} • Peso total: ${order.totalWeightKg} kg",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (order.notes.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Text(
                        text = "Nota: ${order.notes}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text(
                text = "Notificación instantánea multicanal",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NotificationChannelType.entries.forEach { channel ->
                    OutlinedButton(
                        onClick = { onNotifyChannel(channel) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                    ) {
                        Text(channel.name, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            if (order.parsedStatus != DeliveryStatus.ENTREGADO) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onAssignClick, modifier = Modifier.weight(1f)) {
                        Text("Asignar Unidad")
                    }
                    OutlinedButton(
                        onClick = { onUpdateStatus(DeliveryStatus.INCIDENCIA) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = StatusCrimson, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Incidencia", color = StatusCrimson)
                    }
                }
            }
        }
    }
}

@Composable
private fun AssignVehicleDialog(
    order: DeliveryOrder,
    vehicles: List<CargoVehicle>,
    onDismiss: () -> Unit,
    onSelectVehicle: (CargoVehicle) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Asignar unidad a ${order.orderCode}") },
        text = {
            if (vehicles.isEmpty()) {
                Text("No hay vehículos registrados en la flota.")
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    vehicles.forEach { v ->
                        Surface(
                            onClick = { onSelectVehicle(v) },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("${v.code} • ${v.model}", style = MaterialTheme.typography.titleSmall)
                                    Text("${v.driverName} (${v.currentLoadKg}/${v.capacityKg} kg)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(v.parsedStatus.label, style = MaterialTheme.typography.labelSmall, color = FerroOrange)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } }
    )
}

@Composable
private fun CreateDeliveryDialog(
    vehicles: List<CargoVehicle>,
    onDismiss: () -> Unit,
    onConfirm: (DeliveryOrder) -> Unit
) {
    var orderCode by remember { mutableStateOf("ENT-${(1050..1999).random()}") }
    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var zone by remember { mutableStateOf("Corredor Norte") }
    var itemsSummary by remember { mutableStateOf("") }
    var weightText by remember { mutableStateOf("450") }
    var priority by remember { mutableStateOf(DeliveryPriority.NORMAL) }
    var selectedVehicle by remember { mutableStateOf(vehicles.firstOrNull()) }

    val isValid = orderCode.trim().length >= 2 &&
        customerName.trim().length >= 2 &&
        customerPhone.trim().length >= 3 &&
        address.trim().length >= 3 &&
        itemsSummary.trim().isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nueva Entrega a Cliente") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = orderCode,
                    onValueChange = { orderCode = it },
                    label = { Text("Código pedido") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = customerName,
                    onValueChange = { customerName = it },
                    label = { Text("Cliente / Obra") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = customerPhone,
                    onValueChange = { customerPhone = it },
                    label = { Text("Teléfono para notificaciones") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Dirección de entrega") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = zone,
                        onValueChange = { zone = it },
                        label = { Text("Zona") },
                        singleLine = true,
                        modifier = Modifier.weight(1.2f)
                    )
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { weightText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Peso kg") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(0.8f)
                    )
                }
                OutlinedTextField(
                    value = itemsSummary,
                    onValueChange = { itemsSummary = it },
                    label = { Text("Materiales (ej. 30 bultos cemento)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Prioridad", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DeliveryPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.label, maxLines = 1) }
                        )
                    }
                }
                if (vehicles.isNotEmpty()) {
                    Text("Asignar unidad", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(vehicles) { v ->
                            FilterChip(
                                selected = selectedVehicle?.id == v.id,
                                onClick = { selectedVehicle = if (selectedVehicle?.id == v.id) null else v },
                                label = { Text(v.code) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val v = selectedVehicle
                    onConfirm(
                        DeliveryOrder(
                            orderCode = orderCode.trim(),
                            customerName = customerName.trim(),
                            customerPhone = customerPhone.trim(),
                            deliveryAddress = address.trim(),
                            zone = zone.trim().ifEmpty { "Zona General" },
                            itemsSummary = itemsSummary.trim(),
                            totalWeightKg = (weightText.toDoubleOrNull() ?: 100.0).coerceIn(0.0, 50000.0),
                            priority = priority.name,
                            status = if (v != null) DeliveryStatus.CARGANDO.name else DeliveryStatus.PENDIENTE.name,
                            assignedVehicleId = v?.id.orEmpty(),
                            assignedVehicleCode = v?.code.orEmpty(),
                            etaMinutes = if (v != null) 35L else 60L,
                            stopProgress = if (v != null) 0.15 else 0.0
                        )
                    )
                },
                enabled = isValid
            ) {
                Text("Crear y Notificar")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
