package tv.lumo.android.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import tv.lumo.android.core.designsystem.theme.LumoTvShapes
import tv.lumo.android.core.designsystem.theme.LumoTvSpacing

/**
 * A QR code, drawn rather than rasterised.
 *
 * ZXing produces a matrix of bits and this paints it on a Canvas: no bitmap, no
 * image loader, and it stays crisp at whatever size a panel gives it. Quiet zone
 * one module wide, as the specification requires — a QR flush against a dark
 * background is a QR that does not scan.
 *
 * White on white-ish, deliberately: scanners expect dark-on-light, and inverting
 * a QR to match a dark theme is a design choice that costs people the ability to
 * use it.
 */
@Composable
fun LumoTvQrCode(content: String, modifier: Modifier = Modifier, size: Dp = 160.dp) {
    val matrix = remember(content) { encodeQr(content) }

    Box(
        modifier = modifier
            .size(size)
            .clip(LumoTvShapes.large)
            .background(Color.White)
            .padding(LumoTvSpacing.md),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val modules = matrix.width
            val cell = this.size.width / modules

            for (x in 0 until modules) {
                for (y in 0 until matrix.height) {
                    if (!matrix.get(x, y)) continue
                    drawRect(
                        color = Color.Black,
                        topLeft = Offset(x * cell, y * cell),
                        // A hair over one cell: adjacent modules must touch, and
                        // exact arithmetic leaves hairlines that some scanners
                        // read as gaps.
                        size = Size(cell + 1f, cell + 1f),
                    )
                }
            }
        }
    }
}

private fun encodeQr(content: String): BitMatrix = QRCodeWriter().encode(
    content,
    BarcodeFormat.QR_CODE,
    QR_MODULES,
    QR_MODULES,
    mapOf(
        // A television is read at an angle, sometimes off a photograph of the
        // screen. Q recovers from a quarter of the code being unreadable.
        EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.Q,
        EncodeHintType.MARGIN to 1,
    ),
)

/**
 * The requested matrix size in modules.
 *
 * ZXing returns at least what the content needs, so this is a floor rather than a
 * size: the Canvas scales whatever comes back to the space it is given.
 */
private const val QR_MODULES = 256
