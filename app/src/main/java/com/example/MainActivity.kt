package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShapeLine
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShapeLine
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.auth.GoogleAuthManager
import com.example.ui.AppTab
import com.example.ui.EasyAreaViewModel
import com.example.ui.components.InWindowPickerHost
import com.example.ui.components.LocalInWindowPicker
import com.example.ui.components.rememberInWindowPickerController
import com.example.ui.screens.ConverterScreen
import com.example.ui.screens.ImageWorkspaceScreen
import com.example.ui.screens.LogsScreen
import com.example.ui.screens.MapWorkspaceScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShapesScreen
import com.example.ui.theme.EasyAreaTheme
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.IndigoSoft
import com.example.ui.theme.SlateBackground
import com.example.ui.theme.SlateInk500
import com.example.ui.theme.SurfaceWhite

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT,
            ),
            navigationBarStyle = SystemBarStyle.light(
                AndroidColor.WHITE,
                AndroidColor.WHITE,
            ),
        )
        setContent {
            EasyAreaTheme {
                EasyAreaApp()
            }
        }
    }
}

private data class NavTabItem(
    val tab: AppTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val APP_NAV_ITEMS = listOf(
    NavTabItem(AppTab.MAP, "Map", Icons.Rounded.Map, Icons.Outlined.Map),
    NavTabItem(AppTab.IMAGE, "Image", Icons.Rounded.PhotoLibrary, Icons.Outlined.PhotoLibrary),
    NavTabItem(AppTab.SHAPES, "Shapes", Icons.Rounded.ShapeLine, Icons.Outlined.ShapeLine),
    NavTabItem(AppTab.CALC, "Calc", Icons.Rounded.Calculate, Icons.Outlined.Calculate),
    NavTabItem(AppTab.LOGS, "Logs", Icons.Rounded.History, Icons.Outlined.History),
    NavTabItem(AppTab.SETTINGS, "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings),
)

@Composable
fun EasyAreaApp(
    viewModel: EasyAreaViewModel = viewModel(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val pickerController = rememberInWindowPickerController()

    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val authUser by viewModel.authUser.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val allAreaUnits by viewModel.allAreaUnits.collectAsStateWithLifecycle()
    val customUnits by viewModel.customUnitModels.collectAsStateWithLifecycle()
    val savedMeasurements by viewModel.savedMeasurements.collectAsStateWithLifecycle()
    val galleryMaps by viewModel.galleryMaps.collectAsStateWithLifecycle()
    val mapState by viewModel.mapState.collectAsStateWithLifecycle()
    val imageState by viewModel.imageState.collectAsStateWithLifecycle()
    val activeImageMap by viewModel.activeImageMap.collectAsStateWithLifecycle()

    LaunchedEffect(activeTab) {
        pickerController.dismiss()
    }

    // Silent auto-sign-in check on startup for returning Google users
    LaunchedEffect(Unit) {
        val credentialManager = CredentialManager.create(context)
        GoogleAuthManager.attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
        )
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Back press on secondary tabs returns to default Image workspace
    BackHandler(enabled = activeTab != AppTab.IMAGE && pickerController.activeRequest == null) {
        viewModel.selectTab(AppTab.IMAGE)
    }

    CompositionLocalProvider(LocalInWindowPicker provides pickerController) {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = SlateBackground,
                contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                NavigationBar(
                    containerColor = SurfaceWhite,
                    tonalElevation = 0.dp,
                    windowInsets = WindowInsets.navigationBars,
                ) {
                    APP_NAV_ITEMS.forEach { item ->
                        val selected = activeTab == item.tab
                        NavigationBarItem(
                            selected = selected,
                            onClick = { viewModel.selectTab(item.tab) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = item.label,
                                    modifier = Modifier.size(21.dp),
                                )
                            },
                            label = {
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Clip,
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = IndigoPrimary,
                                selectedTextColor = IndigoPrimary,
                                indicatorColor = IndigoSoft,
                                unselectedIconColor = SlateInk500,
                                unselectedTextColor = SlateInk500,
                            ),
                            modifier = Modifier.testTag("nav_tab_${item.tab.name.lowercase()}"),
                        )
                    }
                }
            }
        },
    ) { innerPadding: PaddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            val contentModifier = if (activeTab == AppTab.MAP || activeTab == AppTab.IMAGE) {
                Modifier.fillMaxSize()
            } else {
                Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
            }

            Box(modifier = contentModifier) {
                when (activeTab) {
                    AppTab.MAP -> MapWorkspaceScreen(
                        state = mapState,
                        allAreaUnits = allAreaUnits,
                        galleryMaps = galleryMaps,
                        labelColor = preferences.labelColor,
                        mapLayerType = preferences.mapType,
                        overlayStorage = viewModel.repository.overlayStorage,
                        onSelectAreaUnit = viewModel::setMapAreaUnit,
                        onSelectSecondaryUnit = viewModel::setMapSecondaryUnit,
                        onToggleMark = viewModel::toggleMapMarkMode,
                        onToggleSearch = viewModel::toggleMapSearch,
                        onSearchQueryChange = viewModel::updateMapSearchQuery,
                        onSetSearching = viewModel::setMapSearching,
                        onMoveCamera = viewModel::moveMapCamera,
                        onCameraIdle = viewModel::updateMapCameraIdle,
                        onSelectMapType = viewModel::selectMapType,
                        onAddPoint = viewModel::addMapPoint,
                        onMovePoint = viewModel::moveMapPoint,
                        onInsertPoint = viewModel::insertMapPoint,
                        onRemovePoint = viewModel::removeMapPoint,
                        onUndo = viewModel::undoMapPoint,
                        onClear = viewModel::clearMapSession,
                        onAddLayer = viewModel::addMapLayer,
                        onEditLayer = viewModel::renameMapLayer,
                        onSelectLayer = viewModel::selectMapLayer,
                        onDeleteLayer = viewModel::deleteMapLayer,
                        onEditLayerPins = viewModel::loadMapLayerForEdit,
                        onApplySplitParts = viewModel::applyMapSplitLayers,
                        onImportGeoLayers = viewModel::importGeoLayersToMap,
                        onSaveMeasurement = viewModel::saveMapMeasurement,
                        onImportImageOverlay = viewModel::importMapOverlayImage,
                        onImportKmlKmz = viewModel::importKmlOrKmzFile,
                        onOverlayGalleryMap = viewModel::importGalleryMapAsOverlay,
                        onSelectOverlay = viewModel::selectActiveOverlay,
                        onUpdateOverlayTransform = viewModel::updateOverlayTransform,
                        onToggleOverlayLock = viewModel::toggleOverlayLock,
                        onSetOverlayAdjustOpen = viewModel::setOverlayAdjustOpen,
                        onFitOverlayToView = viewModel::fitActiveOverlayToViewport,
                        onScaleOverlayBy = viewModel::scaleActiveOverlayBy,
                        onRemoveOverlay = viewModel::removeOverlay,
                        onConvertKmlToDaagLayers = viewModel::convertKmlPolygonsToDaagLayers,
                        onClearKmlPlacemarks = viewModel::clearKmlPlacemarks,
                        onExportKmz = viewModel::exportActiveOverlayAsKmz,
                        onMessage = viewModel::emitMessage,
                    )

                    AppTab.IMAGE -> ImageWorkspaceScreen(
                        state = imageState,
                        activeMap = activeImageMap,
                        galleryMaps = galleryMaps,
                        allAreaUnits = allAreaUnits,
                        labelColor = preferences.labelColor,
                        imageStorage = viewModel.repository.imageStorage,
                        mapCenterLat = mapState.cameraLat,
                        mapCenterLng = mapState.cameraLng,
                        onOpenGallery = viewModel::openGallery,
                        onSelectMap = viewModel::openImageMap,
                        onUploadMap = viewModel::uploadUserMap,
                        onDeleteMap = viewModel::deleteUserMap,
                        onSelectAreaUnit = viewModel::setImageAreaUnit,
                        onSelectSecondaryUnit = viewModel::setImageSecondaryUnit,
                        onToggleMark = viewModel::toggleImageMarkMode,
                        onToggleCalibrate = viewModel::toggleImageCalibrateMode,
                        onToggleGeoRef = viewModel::toggleImageGeoRefMode,
                        onUpdateGeoRefCoords = viewModel::updateGeoRefControlPointCoords,
                        onClearGeoRef = viewModel::clearGeoRefControlPoints,
                        onApplyGeoRef = viewModel::applyGeoReferencing,
                        onOpenGeoRefOnMap = viewModel::openGeoReferencedPlotsOnMap,
                        onApplySplitParts = viewModel::applyImageSplitLayers,
                        onCanvasTap = viewModel::onImageCanvasTap,
                        onMovePoint = viewModel::moveImagePoint,
                        onInsertPoint = viewModel::insertImagePoint,
                        onRemovePoint = viewModel::removeImagePoint,
                        onMoveCalibrationPoint = viewModel::moveCalibrationPoint,
                        onMoveGeoRefPoint = viewModel::moveGeoRefControlPointPixel,
                        onEditLayerPins = viewModel::loadImageLayerForEdit,
                        onConfirmCalibration = viewModel::confirmCalibration,
                        onDismissCalibration = viewModel::dismissCalibrationDialog,
                        onUndo = viewModel::undoImagePoint,
                        onClear = viewModel::clearImageSession,
                        onAddLayer = viewModel::addImageLayer,
                        onEditLayer = viewModel::renameImageLayer,
                        onSelectLayer = viewModel::selectImageLayer,
                        onDeleteLayer = viewModel::deleteImageLayer,
                        onSaveMeasurement = viewModel::saveImageMeasurement,
                        onMessage = viewModel::emitMessage,
                    )

                    AppTab.SHAPES -> ShapesScreen(
                        allAreaUnits = allAreaUnits,
                        preferredUnitId = preferences.preferredUnitId,
                        onSaveToLogs = viewModel::saveShapeMeasurement,
                    )

                    AppTab.CALC -> ConverterScreen(
                        allAreaUnits = allAreaUnits,
                        preferredUnitId = preferences.preferredUnitId,
                    )

                    AppTab.LOGS -> LogsScreen(
                        measurements = savedMeasurements,
                        allAreaUnits = allAreaUnits,
                        preferredUnitId = preferences.preferredUnitId,
                        onViewDetails = viewModel::restoreMeasurementToWorkspace,
                        onImportGeoLayers = viewModel::importGeoLayersToMap,
                        onDeleteMeasurement = viewModel::deleteMeasurement,
                        onMessage = viewModel::emitMessage,
                    )

                    AppTab.SETTINGS -> SettingsScreen(
                        authUser = authUser,
                        syncStatus = syncStatus,
                        preferences = preferences,
                        allAreaUnits = allAreaUnits,
                        customUnits = customUnits,
                        onSelectPreferredUnit = viewModel::updatePreferredUnit,
                        onSelectLabelColor = viewModel::updateLabelColor,
                        onAddCustomUnit = viewModel::addCustomUnit,
                        onDeleteCustomUnit = viewModel::deleteCustomUnit,
                        onManualSyncClick = viewModel::triggerManualCloudSync,
                        onExportBackupZip = viewModel::exportBackupZip,
                        onImportBackupZip = viewModel::importBackupZip,
                        onBeforeSignOut = viewModel::stopSyncBeforeSignOut,
                        onMessage = viewModel::emitMessage,
                    )
                }
            }
        }
    }

            InWindowPickerHost(controller = pickerController)
        }
    }
}
