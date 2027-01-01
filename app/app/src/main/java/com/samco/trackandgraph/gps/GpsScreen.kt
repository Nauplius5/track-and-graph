package com.samco.trackandgraph.gps

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import com.samco.trackandgraph.R
import com.samco.trackandgraph.ui.compose.appbar.AppBarConfig
import com.samco.trackandgraph.ui.compose.appbar.LocalTopBarController
import kotlinx.serialization.Serializable

@Serializable
data object GpsNavKey : NavKey

@Composable
fun GpsScreen(navArgs: GpsNavKey) {
    val viewModel: GpsScreenViewModel = hiltViewModel()
    val trace by viewModel.trace.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    var permissionDenied by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        permissionDenied = !granted
        if (granted) viewModel.startRecording()
    }

    GpsTopAppBar(navArgs)
    GpsContent(
        trace = trace,
        permissionDenied = permissionDenied,
        onStart = {
            if (hasLocationPermission(context)) {
                permissionDenied = false
                viewModel.startRecording()
            } else {
                permissionLauncher.launch(arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ))
            }
        },
        onStop = viewModel::stopRecording,
    )
}

@Composable
private fun GpsTopAppBar(navArgs: GpsNavKey) {
    val topBarController = LocalTopBarController.current
    topBarController.Set(
        navArgs,
        AppBarConfig(
            title = stringResource(R.string.gps_tracking),
            backNavigationAction = true,
        ),
    )
}

@Composable
private fun GpsContent(
    trace: GpsTrace?,
    permissionDenied: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
) {
    val points = trace?.points.orEmpty()
    val recording = trace?.isRecording == true
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(if (recording) R.string.gps_recording else R.string.gps_not_recording),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(modifier = Modifier.weight(1f))
            if (trace != null) {
                Text(
                    text = stringResource(R.string.gps_trace_points, points.size),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        Card(modifier = Modifier
            .fillMaxWidth()
            .height(360.dp)) {
            if (points.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.gps_map_placeholder),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            } else {
                GpsRouteMap(points = points, modifier = Modifier.fillMaxSize())
            }
        }

        if (trace == null) {
            Text(
                text = stringResource(R.string.gps_no_trace),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (permissionDenied) {
            Text(
                text = stringResource(R.string.gps_location_permission_required),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        Button(
            onClick = if (recording) onStop else onStart,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                painter = painterResource(if (recording) R.drawable.ic_stop_timer else R.drawable.ic_play_timer),
                contentDescription = null,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = stringResource(if (recording) R.string.gps_stop else R.string.gps_start))
        }

        trace?.points?.lastOrNull()?.let { point ->
            Text(
                text = stringResource(R.string.gps_coordinates, point.latitude, point.longitude),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Text(
            text = stringResource(R.string.gps_storage_note),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun GpsRouteMap(
    points: List<GpsPoint>,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val description = stringResource(R.string.gps_map_description)
    BoxWithConstraints(modifier = modifier) {
        val mappedPoints = remember(points, maxWidth, maxHeight) {
            projectGpsRoute(
                points = points,
                width = with(density) { maxWidth.toPx() },
                height = with(density) { maxHeight.toPx() },
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .semantics { contentDescription = description },
        ) {
            drawRect(Color(0xFFF1F5F9))
            listOf(0.25f, 0.5f, 0.75f).forEach { fraction ->
                drawLine(
                    color = Color(0xFFDDE3EA),
                    start = Offset(size.width * fraction, 0f),
                    end = Offset(size.width * fraction, size.height),
                    strokeWidth = 1f,
                )
                drawLine(
                    color = Color(0xFFDDE3EA),
                    start = Offset(0f, size.height * fraction),
                    end = Offset(size.width, size.height * fraction),
                    strokeWidth = 1f,
                )
            }
            if (mappedPoints.size > 1) {
                val path = Path().apply {
                    mappedPoints.forEachIndexed { index, point ->
                        val offset = Offset(point.x, point.y)
                        if (index == 0) moveTo(offset.x, offset.y) else lineTo(offset.x, offset.y)
                    }
                }
                drawPath(
                    path = path,
                    color = Color(0xFF1976D2),
                    style = Stroke(
                        width = 5f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
            }
            mappedPoints.firstOrNull()?.let { point ->
                drawCircle(
                    color = Color(0xFF2E7D32),
                    radius = 11f,
                    center = Offset(point.x, point.y),
                )
            }
            mappedPoints.lastOrNull()?.let { point ->
                drawCircle(
                    color = Color(0xFFC62828),
                    radius = 11f,
                    center = Offset(point.x, point.y),
                )
            }
        }
    }
}

private fun hasLocationPermission(context: Context): Boolean {
    val fineGranted = androidx.core.content.ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED
    val coarseGranted = androidx.core.content.ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED
    return fineGranted || coarseGranted
}
