package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Speed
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
import com.example.data.model.UiState
import com.example.data.model.VehicleStatus
import com.example.data.model.VehicleType
import com.example.service.LocationTracker
import com.example.ui.components.EmptyOperationsBanner
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.LiveFleetRadarMap
import com.example.ui.components.StatusBadge
import com.example.ui.components.vehicleStatusColors
import com.example.ui.theme.FerroOrange
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusSky
import java.util.Locale

@Composable
fun RoutesMonitorScreen(
    vehiclesState: UiState<List<CargoVehicle>>,
    deliveriesState: UiState<List<DeliveryOrder>>,
    selectedVehicleId: String?,
    liveGpsVehicleId: String?,
    isWideLayout: Boolean,
    onSelectVehicle: (String?) -> Unit,
    onSaveVehicle: (CargoVehicle, Boolean) -> Unit,
    onAdvanceCheckpoint: (CargoVehicle) -> Unit,
    onToggleLiveGps: (CargoVehicle) -> Unit,
    onDeleteVehicle: (String) -> Unit,
    onSeedDemo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showVehicleDialog by remember { mutableStateOf(false) }
    var editingVehicle by remember { mutableStateOf<CargoVehicle?>(null) }
    var pendingGpsVehicle by remember { mutableStateOf<CargoVehicle?>(null) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            pendingGpsVehicle?.let { onToggleLiveGps(it) }
        }
        pendingGpsVehicle = null
    }

    val triggerLiveGps: (CargoVehicle) -> Unit = { vehicle ->
        val tracker = LocationTracker(context)
        if (tracker.hasLocationPermission()) {
            onToggleLiveGps(vehicle)
        } else {
            pendingGpsVehicle = vehicle
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    when (vehiclesState) {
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
                Text(
                    text = vehiclesState.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
        is UiState.Success -> {
            val vehicles = vehiclesState.data
            val deliveries = (deliveriesState as? UiState.Success)?.data.orEmpty()
            val selectedVehicle = vehicles.firstOrNull { it.id == selectedVehicleId } ?: vehicles.firstOrNull()

            if (vehicles.isEmpty()) {
                Box(
                    modifier = modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyOperationsBanner(
                        title = "Sin unidades registradas",
                        description = "Agrega los camiones y camionetas de tu ferretería para rastrear rutas en tiempo real o carga una plantilla operativa.",
                        primaryButtonLabel = "Nueva unidad",
                        onPrimaryClick = {
                            editingVehicle = null
                            showVehicleDialog = true
                        },
                        onSeedClick = onSeedDemo
                    )
                }
            } else if (isWideLayout) {
                Row(
                    modifier = modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    LazyColumn(
                        modifier = Modifier.weight(1.1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 84.dp)
                    ) {
                        item {
                            RoutesHeaderStrip(
                                vehicles = vehicles,
                                onAddClick = {
                                    editingVehicle = null
                                    showVehicleDialog = true
                                }
                            )
                        }
                        item {
                            LiveFleetRadarMap(
                                vehicles = vehicles,
                                selectedVehicleId = selectedVehicle?.id,
                                onSelectVehicle = { onSelectVehicle(it.id) }
                            )
                        }
                        items(vehicles, key = { it.id }) { vehicle ->
                            VehicleListCard(
                                vehicle = vehicle,
                                isSelected = vehicle.id == selectedVehicle?.id,
                                isGpsStreaming = liveGpsVehicleId == vehicle.id,
                                onClick = { onSelectVehicle(vehicle.id) }
                            )
                        }
                    }

                    Box(modifier = Modifier.weight(0.9f)) {
                        if (selectedVehicle != null) {
                            VehicleTelemetryDetailPanel(
                                vehicle = selectedVehicle,
                                assignedDeliveries = deliveries.filter { it.assignedVehicleId == selectedVehicle.id },
                                isGpsStreaming = liveGpsVehicleId == selectedVehicle.id,
                                onAdvanceCheckpoint = { onAdvanceCheckpoint(selectedVehicle) },
                                onToggleGps = { triggerLiveGps(selectedVehicle) },
                                onEdit = {
                                    editingVehicle = selectedVehicle
                                    showVehicleDialog = true
                                },
                                onDelete = { onDeleteVehicle(selectedVehicle.id) }
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        RoutesHeaderStrip(
                            vehicles = vehicles,
                            onAddClick = {
                                editingVehicle = null
                                showVehicleDialog = true
                            }
                        )
                    }
                    item {
                        LiveFleetRadarMap(
                            vehicles = vehicles,
                            selectedVehicleId = selectedVehicle?.id,
                            onSelectVehicle = { onSelectVehicle(it.id) }
                        )
                    }
                    if (selectedVehicle != null) {
                        item {
                            VehicleTelemetryDetailPanel(
                                vehicle = selectedVehicle,
                                assignedDeliveries = deliveries.filter { it.assignedVehicleId == selectedVehicle.id },
                                isGpsStreaming = liveGpsVehicleId == selectedVehicle.id,
                                onAdvanceCheckpoint = { onAdvanceCheckpoint(selectedVehicle) },
                                onToggleGps = { triggerLiveGps(selectedVehicle) },
                                onEdit = {
                                    editingVehicle = selectedVehicle
                                    showVehicleDialog = true
                                },
                                onDelete = { onDeleteVehicle(selectedVehicle.id) }
                            )
                        }
                    }
                    item {
                        Text(
                            text = "Unidades de Carga (${vehicles.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    items(vehicles, key = { it.id }) { vehicle ->
                        VehicleListCard(
                            vehicle = vehicle,
                            isSelected = vehicle.id == selectedVehicle?.id,
                            isGpsStreaming = liveGpsVehicleId == vehicle.id,
                            onClick = { onSelectVehicle(vehicle.id) }
                        )
                    }
                }
            }
        }
    }

    if (showVehicleDialog) {
        VehicleFormDialog(
            initial = editingVehicle,
            onDismiss = { showVehicleDialog = false },
            onConfirm = { vehicle ->
                onSaveVehicle(vehicle, editingVehicle != null)
                showVehicleDialog = false
            }
        )
    }
}

@Composable
private fun RoutesHeaderStrip(
    vehicles: List<CargoVehicle>,
    onAddClick: () -> Unit
) {
    val activeCount = vehicles.count { it.parsedStatus == VehicleStatus.EN_RUTA }
    val loadingCount = vehicles.count { it.parsedStatus == VehicleStatus.CARGANDO }
    val totalCapacity = vehicles.sumOf { it.capacityKg }.coerceAtLeast(1L)
    val totalLoad = vehicles.sumOf { it.currentLoadKg }
    val utilization = ((totalLoad.toDouble() / totalCapacity.toDouble()) * 100.0).toInt()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Monitoreo de Flota",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Telemetría en vivo y control de corredores",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = onAddClick,
                modifier = Modifier.testTag("add_vehicle_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Unidad")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            KpiMetricCard(
                title = "En Ruta",
                value = "$activeCount",
                subtitle = "$loadingCount cargando",
                icon = Icons.Filled.LocalShipping,
                accentColor = StatusSky,
                modifier = Modifier.weight(1f)
            )
            KpiMetricCard(
                title = "Carga Flota",
                value = "$utilization%",
                subtitle = "$totalLoad / $totalCapacity kg",
                icon = Icons.Filled.Speed,
                accentColor = FerroOrange,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun VehicleListCard(
    vehicle: CargoVehicle,
    isSelected: Boolean,
    isGpsStreaming: Boolean,
    onClick: () -> Unit
) {
    val (accent, bg) = vehicleStatusColors(vehicle.parsedStatus)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("vehicle_card_${vehicle.code}"),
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
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = vehicle.code,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = FerroOrange,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "${vehicle.model} • ${vehicle.plate}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${vehicle.driverName} • ${vehicle.currentZone}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                StatusBadge(
                    text = if (isGpsStreaming) "GPS VIVO" else vehicle.parsedStatus.label,
                    accentColor = if (isGpsStreaming) StatusEmerald else accent,
                    containerColor = bg
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LinearProgressIndicator(
                    progress = { vehicle.routeProgress.toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = accent,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
                Text(
                    text = "${(vehicle.routeProgress * 100).toInt()}% ruta",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun VehicleTelemetryDetailPanel(
    vehicle: CargoVehicle,
    assignedDeliveries: List<DeliveryOrder>,
    isGpsStreaming: Boolean,
    onAdvanceCheckpoint: () -> Unit,
    onToggleGps: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val (accent, bg) = vehicleStatusColors(vehicle.parsedStatus)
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = vehicle.code,
                            style = MaterialTheme.typography.titleLarge,
                            color = FerroOrange
                        )
                        StatusBadge(
                            text = vehicle.parsedStatus.label,
                            accentColor = accent,
                            containerColor = bg
                        )
                    }
                    Text(
                        text = "${vehicle.model} (${vehicle.parsedType.label}) • ${vehicle.plate}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_vehicle_button")) {
                        Icon(Icons.Filled.Edit, contentDescription = "Editar unidad")
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_vehicle_button")) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = "Eliminar unidad",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(16.dp), tint = FerroOrange)
                        Text(vehicle.driverName, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (vehicle.driverPhone.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.Phone, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(vehicle.driverPhone, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = String.format(Locale.US, "%.1f km/h", vehicle.speedKmh),
                        style = MaterialTheme.typography.titleMedium,
                        color = StatusSky
                    )
                    Text(
                        text = String.format(Locale.US, "%.4f, %.4f", vehicle.latitude, vehicle.longitude),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Carga útil: ${vehicle.currentLoadKg} / ${vehicle.capacityKg} kg",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${(vehicle.loadRatio * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = FerroOrange
                    )
                }
                LinearProgressIndicator(
                    progress = { vehicle.loadRatio },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = FerroOrange,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            }

            if (assignedDeliveries.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Entregas asignadas (${assignedDeliveries.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = FerroOrange
                        )
                        assignedDeliveries.take(3).forEach { order ->
                            Text(
                                text = "• ${order.orderCode} — ${order.customerName} (${order.parsedStatus.label})",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onToggleGps,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("toggle_gps_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = if (isGpsStreaming) Icons.Filled.GpsOff else Icons.Filled.GpsFixed,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = if (isGpsStreaming) StatusEmerald else FerroOrange
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (isGpsStreaming) "Detener GPS" else "Transmitir GPS")
                }
                Button(
                    onClick = onAdvanceCheckpoint,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("advance_route_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(Icons.Filled.Navigation, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Avanzar ruta")
                }
            }
        }
    }
}

@Composable
private fun VehicleFormDialog(
    initial: CargoVehicle?,
    onDismiss: () -> Unit,
    onConfirm: (CargoVehicle) -> Unit
) {
    var code by remember { mutableStateOf(initial?.code ?: "FR-05") }
    var plate by remember { mutableStateOf(initial?.plate ?: "") }
    var model by remember { mutableStateOf(initial?.model ?: "") }
    var driverName by remember { mutableStateOf(initial?.driverName ?: "") }
    var driverPhone by remember { mutableStateOf(initial?.driverPhone ?: "") }
    var capacityText by remember { mutableStateOf((initial?.capacityKg ?: 3500L).toString()) }
    var currentLoadText by remember { mutableStateOf((initial?.currentLoadKg ?: 0L).toString()) }
    var zone by remember { mutableStateOf(initial?.currentZone ?: "Ferretería Central") }
    var selectedType by remember { mutableStateOf(initial?.parsedType ?: VehicleType.CAMION_3_5T) }
    var selectedStatus by remember { mutableStateOf(initial?.parsedStatus ?: VehicleStatus.DISPONIBLE) }

    val isValid = code.trim().isNotEmpty() && plate.trim().length >= 2 &&
        model.trim().length >= 2 && driverName.trim().length >= 2

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (initial == null) "Registrar Unidad de Carga" else "Editar Unidad ${initial.code}")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it },
                        label = { Text("Código") },
                        singleLine = true,
                        modifier = Modifier.weight(0.9f)
                    )
                    OutlinedTextField(
                        value = plate,
                        onValueChange = { plate = it },
                        label = { Text("Placas") },
                        singleLine = true,
                        modifier = Modifier.weight(1.1f)
                    )
                }
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = { Text("Vehículo / Modelo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = driverName,
                    onValueChange = { driverName = it },
                    label = { Text("Operador") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = driverPhone,
                    onValueChange = { driverPhone = it },
                    label = { Text("Teléfono operador") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = capacityText,
                        onValueChange = { capacityText = it.filter { c -> c.isDigit() } },
                        label = { Text("Capacidad kg") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = currentLoadText,
                        onValueChange = { currentLoadText = it.filter { c -> c.isDigit() } },
                        label = { Text("Carga kg") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = zone,
                    onValueChange = { zone = it },
                    label = { Text("Corredor / Zona") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Tipo de unidad", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VehicleType.entries.take(2).forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(type.label, maxLines = 1) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VehicleType.entries.drop(2).forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(type.label, maxLines = 1) }
                        )
                    }
                }
                Text("Estado operativo", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VehicleStatus.entries.take(2).forEach { st ->
                        FilterChip(
                            selected = selectedStatus == st,
                            onClick = { selectedStatus = st },
                            label = { Text(st.label, maxLines = 1) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VehicleStatus.entries.drop(2).forEach { st ->
                        FilterChip(
                            selected = selectedStatus == st,
                            onClick = { selectedStatus = st },
                            label = { Text(st.label, maxLines = 1) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cap = (capacityText.toLongOrNull() ?: 3500L).coerceIn(100L, 50000L)
                    val load = (currentLoadText.toLongOrNull() ?: 0L).coerceIn(0L, cap)
                    onConfirm(
                        (initial ?: CargoVehicle()).copy(
                            code = code.trim(),
                            plate = plate.trim().uppercase(),
                            model = model.trim(),
                            driverName = driverName.trim(),
                            driverPhone = driverPhone.trim(),
                            vehicleType = selectedType.name,
                            status = selectedStatus.name,
                            capacityKg = cap,
                            currentLoadKg = load,
                            currentZone = zone.trim().ifEmpty { "Ferretería Central" }
                        )
                    )
                },
                enabled = isValid
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
