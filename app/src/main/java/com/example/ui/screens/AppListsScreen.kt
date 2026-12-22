package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppListType
import com.example.data.InstalledAppInfo
import com.example.data.MFloatingConfig
import com.example.ui.components.AppIconImage
import com.example.ui.components.LuxuryCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.BrightGold
import com.example.ui.theme.CardStroke
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ElevatedCard
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.RecordingRed
import com.example.ui.theme.SlateCard
import com.example.ui.theme.WarmIvory

@Composable
fun AppListsScreen(
    config: MFloatingConfig,
    selectedListType: AppListType,
    installedApps: List<InstalledAppInfo>,
    isLoadingApps: Boolean,
    searchQuery: String,
    showSystemApps: Boolean,
    onSelectListType: (AppListType) -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleSystemApps: (Boolean) -> Unit,
    onToggleApp: (AppListType, String) -> Unit,
    onMoveApp: (AppListType, String, Int) -> Unit,
    onMoveAppToTop: (AppListType, String) -> Unit,
    onRemoveApp: (AppListType, String) -> Unit,
    onClearList: (AppListType) -> Unit,
    onRefreshApps: () -> Unit
) {
    val selectedPackages = if (selectedListType == AppListType.TRIGGER) {
        config.triggerApps
    } else {
        config.panelApps
    }
    val selectedAccent = if (selectedListType == AppListType.TRIGGER) ChampagneGold else EmeraldAccent

    val selectedAppsOrdered by remember(selectedPackages, installedApps) {
        derivedStateOf {
            val map = installedApps.associateBy { it.packageName }
            selectedPackages.map { pkg ->
                map[pkg] ?: InstalledAppInfo(
                    packageName = pkg,
                    label = pkg,
                    isSystemApp = false,
                    isResizeable = true,
                    targetSdkVersion = 34,
                    icon = null
                )
            }
        }
    }

    val filteredApps by remember(installedApps, searchQuery, showSystemApps, selectedPackages) {
        derivedStateOf {
            val q = searchQuery.trim().lowercase()
            installedApps.filter { app ->
                val matchesSystem = showSystemApps || !app.isSystemApp || app.packageName in selectedPackages
                val matchesQuery = q.isEmpty() ||
                    app.label.lowercase().contains(q) ||
                    app.packageName.lowercase().contains(q)
                matchesSystem && matchesQuery
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Segmented Switcher for the TWO COMPLETELY INDEPENDENT LISTS
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SlateCard)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AppListType.entries.forEach { listType ->
                    val isSelected = selectedListType == listType
                    val count = if (listType == AppListType.TRIGGER) {
                        config.triggerApps.size
                    } else {
                        config.panelApps.size
                    }
                    val accent = if (listType == AppListType.TRIGGER) ChampagneGold else EmeraldAccent
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clickable { onSelectListType(listType) }
                            .testTag("list_tab_${listType.name.lowercase()}"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) accent else ElevatedCard.copy(alpha = 0.35f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "${listType.labelAr} ($count)",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSelected) ObsidianBlack else WarmIvory,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = selectedListType.subtitleAr,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        // Ordered Selected Section (with Up/Down/Top/Remove controls)
        if (selectedAppsOrdered.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "المحددة بالترتيب (${selectedAppsOrdered.size})",
                    subtitle = "يُحفظ الترتيب تلقائيًا دون أي زر حفظ",
                    trailing = {
                        TextButton(
                            onClick = { onClearList(selectedListType) },
                            modifier = Modifier.testTag("clear_selected_list_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = null,
                                tint = RecordingRed,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("مسح", color = RecordingRed)
                        }
                    }
                )
            }

            itemsIndexed(
                items = selectedAppsOrdered,
                key = { _, app -> "sel_${selectedListType.name}_${app.packageName}" }
            ) { index, app ->
                LuxuryCard(
                    borderColor = selectedAccent.copy(alpha = 0.35f),
                    containerColor = ElevatedCard,
                    contentPadding = 10.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(selectedAccent.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = selectedAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        AppIconImage(drawable = app.icon, contentDescription = app.label, size = 36.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = WarmIvory,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = app.packageName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (index > 0) {
                            IconButton(
                                onClick = { onMoveAppToTop(selectedListType, app.packageName) },
                                modifier = Modifier.testTag("move_top_${app.packageName}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VerticalAlignTop,
                                    contentDescription = "نقل للأعلى",
                                    tint = BrightGold,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onMoveApp(selectedListType, app.packageName, -1) },
                                modifier = Modifier.testTag("move_up_${app.packageName}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowUpward,
                                    contentDescription = "تحريك لأعلى",
                                    tint = WarmIvory,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (index < selectedAppsOrdered.lastIndex) {
                            IconButton(
                                onClick = { onMoveApp(selectedListType, app.packageName, 1) },
                                modifier = Modifier.testTag("move_down_${app.packageName}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowDownward,
                                    contentDescription = "تحريك لأسفل",
                                    tint = WarmIvory,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = { onRemoveApp(selectedListType, app.packageName) },
                            modifier = Modifier.testTag("remove_app_${app.packageName}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "إزالة من القائمة",
                                tint = RecordingRed,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Search Bar & Filters
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("apps_search_input"),
                singleLine = true,
                placeholder = { Text("ابحث باسم التطبيق أو الحزمة…") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = ChampagneGold
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "مسح البحث"
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ChampagneGold,
                    unfocusedBorderColor = CardStroke,
                    focusedContainerColor = SlateCard,
                    unfocusedContainerColor = SlateCard
                )
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                FilterChip(
                    selected = showSystemApps,
                    onClick = { onToggleSystemApps(!showSystemApps) },
                    label = { Text("إظهار تطبيقات النظام") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = GoldContainer,
                        selectedLabelColor = BrightGold
                    ),
                    modifier = Modifier.testTag("toggle_system_apps_chip")
                )
                IconButton(
                    onClick = onRefreshApps,
                    modifier = Modifier.testTag("refresh_apps_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "تحديث قائمة التطبيقات",
                        tint = EmeraldBright
                    )
                }
            }
        }

        item {
            SectionHeader(
                title = "التطبيقات المثبتة (${filteredApps.size})",
                subtitle = "اضغط على أي تطبيق لإضافته أو إزالته من ${selectedListType.labelAr}"
            )
        }

        if (isLoadingApps) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = ChampagneGold)
                }
            }
        } else if (filteredApps.isEmpty()) {
            item {
                LuxuryCard(contentPadding = 24.dp) {
                    Text(
                        text = "لم يتم العثور على تطبيقات مطابقة للبحث.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(
                items = filteredApps,
                key = { "all_${selectedListType.name}_${it.packageName}" }
            ) { app ->
                val isSelected = app.packageName in selectedPackages
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleApp(selectedListType, app.packageName) }
                        .testTag("app_item_${app.packageName}"),
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) selectedAccent.copy(alpha = 0.12f) else SlateCard,
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) selectedAccent.copy(alpha = 0.65f) else CardStroke
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIconImage(drawable = app.icon, contentDescription = app.label, size = 42.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = WarmIvory,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = app.packageName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            if (app.isSystemApp) {
                                StatusPill(
                                    text = "نظام",
                                    accentColor = BrightGold,
                                    containerColor = GoldContainer
                                )
                            } else {
                                StatusPill(
                                    text = if (app.isResizeable) "يدعم تغيير الحجم (API ${app.targetSdkVersion})" else "قد يفرض شاشة كاملة",
                                    accentColor = EmeraldBright,
                                    containerColor = EmeraldContainer
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.AddCircleOutline,
                            contentDescription = if (isSelected) "مضاف" else "إضافة",
                            tint = if (isSelected) selectedAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }
    }
}
