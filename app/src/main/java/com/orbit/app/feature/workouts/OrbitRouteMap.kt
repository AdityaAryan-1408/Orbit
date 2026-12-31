package com.orbit.app.feature.workouts

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.orbit.app.core.database.RoutePoint
import com.orbit.app.core.designsystem.theme.LocalOrbitColors
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline

@Composable
fun OrbitRouteMap(
    points: List<RoutePoint>,
    followLatest: Boolean,
    modifier: Modifier = Modifier,
    height: Dp = 200.dp
) {
    val context = LocalContext.current
    val colors = LocalOrbitColors.current
    val accentInt = colors.accent.toArgb()

    remember {
        Configuration.getInstance().userAgentValue = context.packageName
    }

    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(16.0)
        }
    }

    DisposableEffect(mapView) {
        mapView.onResume()
        onDispose {
            mapView.onPause()
            mapView.onDetach()
        }
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(18.dp)),
        update = { map ->
            map.overlays.clear()
            if (points.isNotEmpty()) {
                val geoPoints = points.map { GeoPoint(it.lat, it.lng) }

                if (geoPoints.size >= 2) {
                    val polyline = Polyline(map).apply {
                        setPoints(geoPoints)
                        outlinePaint.color = accentInt
                        outlinePaint.strokeWidth = 10f
                        outlinePaint.isAntiAlias = true
                    }
                    map.overlays.add(polyline)
                }

                val startMarker = Marker(map).apply {
                    position = geoPoints.first()
                    title = "Start"
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                }
                map.overlays.add(startMarker)

                if (geoPoints.size >= 2) {
                    val endMarker = Marker(map).apply {
                        position = geoPoints.last()
                        title = if (followLatest) "You" else "Finish"
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    }
                    map.overlays.add(endMarker)
                }

                if (followLatest || geoPoints.size == 1) {
                    map.controller.animateTo(geoPoints.last())
                } else {
                    val box = BoundingBox.fromGeoPointsSafe(geoPoints)
                    map.post {
                        runCatching {
                            map.zoomToBoundingBox(box, true, 64)
                        }
                    }
                }
            }
            map.invalidate()
        }
    )
}
