package app.guftagu

import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import org.junit.Assert.*
import org.junit.Test

class QrCodeTest {
    @Test fun zxingEncodesAndDecodesPairingUri() {
        val uri = PairProtocol.formatPairUri(
            PairProtocol.PairUri(
                ticket = "ticket_test_1234567890",
                alias = "Sara",
                role = "nurturer",
                script = "hi",
                nonce = "abc987",
            )
        )
        val size = 256
        val matrix = QRCodeWriter().encode(uri, BarcodeFormat.QR_CODE, size, size)
        val luminance = ByteArray(size * size) { i ->
            val x = i % size
            val y = i / size
            if (matrix[x, y]) 0 else 255.toByte()
        }
        val decoded = decodeQrLuminance(luminance, size, size)
        assertEquals(uri, decoded)
    }
}
