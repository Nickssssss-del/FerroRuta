package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.InventoryCategory
import com.example.data.model.InventoryItem
import com.example.data.model.UiState
import com.example.ui.components.EmptyOperationsBanner
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.FerroOrange
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusCrimsonBg
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldBg
import java.util.Locale

@Composable
fun InventoryScreen(
    inventoryState: UiState<List<InventoryItem>>,
    isWideLayout: Boolean,
    onSaveItem: (InventoryItem, Boolean) -> Unit,
    onAdjustStock: (InventoryItem, Long) -> Unit,
    onDeleteItem: (String) -> Unit,
    onSeedDemo: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<InventoryCategory?>(null) }
    var showOnlyLowStock by remember { mutableStateOf(false) }
    var showDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<InventoryItem?>(null) }

    when (inventoryState) {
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
                Text(inventoryState.message, color = MaterialTheme.colorScheme.error)
            }
        }
        is UiState.Success -> {
            val allItems = inventoryState.data
            val lowStockItems = allItems.filter { it.needsRestock }
            val filtered = allItems.filter { item ->
                val catOk = selectedCategory == null || item.parsedCategory == selectedCategory
                val lowOk = !showOnlyLowStock || item.needsRestock
                val q = searchQuery.trim().lowercase()
                val qOk = q.isEmpty() || item.name.lowercase().contains(q) || item.sku.lowercase().contains(q)
                catOk && lowOk && qOk
            }

            if (allItems.isEmpty()) {
                Box(
                    modifier = modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyOperationsBanner(
                        title = "Almacén sin materiales",
                        description = "Registra cemento, acero, herramientas y plomería para controlar existencias, peso de carga y alertas de reposición.",
                        primaryButtonLabel = "Nuevo material",
                        onPrimaryClick = {
                            editingItem = null
                            showDialog = true
                        },
                        onSeedClick = onSeedDemo
                    )
                }
            } else {
                LazyColumn(
                    modifier = modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        WarehouseHeaderBanner(
                            totalSkus = allItems.size,
                            lowStockCount = lowStockItems.size,
                            totalValue = allItems.sumOf { it.stock * it.unitPrice },
                            onAddClick = {
                                editingItem = null
                                showDialog = true
                            }
                        )
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            KpiMetricCard(
                                title = "SKUs en Almacén",
                                value = "${allItems.size}",
                                subtitle = "${allItems.sumOf { it.stock }} unidades totales",
                                icon = Icons.Filled.Inventory2,
                                accentColor = FerroOrange,
                                modifier = Modifier.weight(1f)
                            )
                            KpiMetricCard(
                                title = "Alertas Stock",
                                value = "${lowStockItems.size}",
                                subtitle = if (lowStockItems.isEmpty()) "Nivel óptimo" else "Requiere reposición",
                                icon = Icons.Filled.Warning,
                                accentColor = if (lowStockItems.isEmpty()) StatusEmerald else StatusCrimson,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            placeholder = { Text("Buscar por SKU o material…") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = showOnlyLowStock,
                                    onClick = { showOnlyLowStock = !showOnlyLowStock },
                                    label = { Text("Stock bajo (${lowStockItems.size})") }
                                )
                            }
                            item {
                                FilterChip(
                                    selected = selectedCategory == null,
                                    onClick = { selectedCategory = null },
                                    label = { Text("Todos") }
                                )
                            }
                            items(InventoryCategory.entries) { cat ->
                                FilterChip(
                                    selected = selectedCategory == cat,
                                    onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                                    label = { Text(cat.label) }
                                )
                            }
                        }
                    }

                    if (isWideLayout) {
                        val rows = filtered.chunked(2)
                        items(rows) { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                pair.forEach { item ->
                                    InventoryItemCard(
                                        item = item,
                                        onDecrease = { onAdjustStock(item, -1L) },
                                        onIncrease = { onAdjustStock(item, 1L) },
                                        onEdit = {
                                            editingItem = item
                                            showDialog = true
                                        },
                                        onDelete = { onDeleteItem(item.id) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        items(filtered, key = { it.id }) { item ->
                            InventoryItemCard(
                                item = item,
                                onDecrease = { onAdjustStock(item, -1L) },
                                onIncrease = { onAdjustStock(item, 1L) },
                                onEdit = {
                                    editingItem = item
                                    showDialog = true
                                },
                                onDelete = { onDeleteItem(item.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        InventoryFormDialog(
            initial = editingItem,
            onDismiss = { showDialog = false },
            onConfirm = { item ->
                onSaveItem(item, editingItem != null)
                showDialog = false
            }
        )
    }
}

@Composable
private fun WarehouseHeaderBanner(
    totalSkus: Int,
    lowStockCount: Int,
    totalValue: Double,
    onAddClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_warehouse_banner),
                contentDescription = stringResource(R.string.cd_warehouse_banner),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color(0xEE14171A), Color(0xAA171B21))
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center)
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Control de Inventarios",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White
                    )
                    Text(
                        text = String.format(Locale.US, "Valor en patio: $%,.0f • %d SKUs", totalValue, totalSkus),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD1D5DB)
                    )
                    if (lowStockCount > 0) {
                        Text(
                            text = "$lowStockCount artículos debajo del mínimo",
                            style = MaterialTheme.typography.labelSmall,
                            color = FerroOrange
                        )
                    }
                }
                Button(
                    onClick = onAddClick,
                    modifier = Modifier.testTag("add_inventory_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FerroOrange,
                        contentColor = Color(0xFF140900)
                    )
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("SKU", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun InventoryItemCard(
    item: InventoryItem,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLow = item.needsRestock
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("inventory_card_${item.sku}"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isLow) StatusCrimson.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outline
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = item.sku,
                            style = MaterialTheme.typography.labelSmall,
                            color = FerroOrange,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = item.aisleLocation,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusBadge(
                    text = if (isLow) "Stock Bajo" else item.parsedCategory.label,
                    accentColor = if (isLow) StatusCrimson else StatusEmerald,
                    containerColor = if (isLow) StatusCrimsonBg else StatusEmeraldBg
                )
            }

            Text(
                text = item.name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "${item.stock} ${item.unit}",
                        style = MaterialTheme.typography.titleLarge,
                        color = if (isLow) StatusCrimson else MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = String.format(Locale.US, "Mín: %d • %.1f kg/u • $%,.0f", item.minStock, item.weightKg, item.unitPrice),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        IconButton(
                            onClick = onDecrease,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("stock_dec_${item.sku}")
                        ) {
                            Icon(Icons.Filled.Remove, contentDescription = "Reducir stock")
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        IconButton(
                            onClick = onIncrease,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("stock_inc_${item.sku}")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Aumentar stock", tint = FerroOrange)
                        }
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Filled.Edit, contentDescription = "Editar artículo")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = "Eliminar artículo",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InventoryFormDialog(
    initial: InventoryItem?,
    onDismiss: () -> Unit,
    onConfirm: (InventoryItem) -> Unit
) {
    var sku by remember { mutableStateOf(initial?.sku ?: "FER-NEW-01") }
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var category by remember { mutableStateOf(initial?.parsedCategory ?: InventoryCategory.CONSTRUCCION) }
    var stockText by remember { mutableStateOf((initial?.stock ?: 20L).toString()) }
    var minStockText by remember { mutableStateOf((initial?.minStock ?: 10L).toString()) }
    var unit by remember { mutableStateOf(initial?.unit ?: "piezas") }
    var weightText by remember { mutableStateOf((initial?.weightKg ?: 5.0).toString()) }
    var aisle by remember { mutableStateOf(initial?.aisleLocation ?: "Pasillo A-1") }
    var priceText by remember { mutableStateOf((initial?.unitPrice ?: 150.0).toString()) }

    val isValid = sku.trim().length >= 2 && name.trim().length >= 2 && unit.trim().isNotEmpty() && aisle.trim().isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nuevo Material de Ferretería" else "Editar ${initial.sku}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sku,
                        onValueChange = { sku = it },
                        label = { Text("SKU") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = aisle,
                        onValueChange = { aisle = it },
                        label = { Text("Pasillo") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Descripción del material") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = stockText,
                        onValueChange = { stockText = it.filter { c -> c.isDigit() } },
                        label = { Text("Stock") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minStockText,
                        onValueChange = { minStockText = it.filter { c -> c.isDigit() } },
                        label = { Text("Mínimo") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it },
                        label = { Text("Unidad") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { weightText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Peso kg") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Precio $") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                Text("Categoría", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(InventoryCategory.entries) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        (initial ?: InventoryItem()).copy(
                            sku = sku.trim().uppercase(),
                            name = name.trim(),
                            category = category.name,
                            stock = (stockText.toLongOrNull() ?: 0L).coerceIn(0L, 1000000L),
                            minStock = (minStockText.toLongOrNull() ?: 10L).coerceIn(0L, 100000L),
                            unit = unit.trim(),
                            weightKg = (weightText.toDoubleOrNull() ?: 1.0).coerceIn(0.0, 10000.0),
                            aisleLocation = aisle.trim(),
                            unitPrice = (priceText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 1000000.0)
                        )
                    )
                },
                enabled = isValid
            ) {
                Text("Guardar")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
