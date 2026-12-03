package org.factura

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.File
import java.util.Locale

data class Linea(
    val cantidad: Double,
    val concepto: String,
    val precio: Double,
    val km: Double,
    val importe: Double
)

data class Factura(
    val fecha: String,
    val numero: String,
    val sr: String,
    val dni: String,
    val domicilio: String,
    val poblacion: String,
    val lineas: List<Linea>,
    val base: Double,
    val iva: Double,
    val total: Double
)

/** Dibuja la factura en un A4 (595 x 842 pt) con el diseño de plantilla.xlsx. */
object PdfBuilder {

    private val es = Locale("es", "ES")

    private fun eur(v: Double) = String.format(es, "%,.2f", v) + " €"

    private fun numero(v: Double) =
        if (v == Math.floor(v)) v.toLong().toString() else v.toString().replace('.', ',')

    private fun paint(size: Float, estilo: Int = Typeface.NORMAL, familia: Typeface = Typeface.SANS_SERIF) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = size
            typeface = Typeface.create(familia, estilo)
        }

    private fun Canvas.txt(
        s: String, x: Float, y: Float, p: Paint,
        align: Paint.Align = Paint.Align.LEFT, maxAncho: Float = 0f
    ) {
        if (s.isEmpty()) return
        val q = Paint(p)
        q.textAlign = align
        if (maxAncho > 0f) {
            while (q.textSize > 5.5f && q.measureText(s) > maxAncho) q.textSize -= 0.5f
        }
        drawText(s, x, y, q)
    }

    fun crear(ctx: Context, f: Factura, destino: File) {
        val doc = PdfDocument()
        val pagina = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        val c = pagina.canvas

        val normal = paint(9f)
        val negrita = paint(9f, Typeface.BOLD)
        val negritaP = paint(8.5f, Typeface.BOLD)
        val firma = paint(21f, Typeface.ITALIC, Typeface.SERIF)
        val borde = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 0.6f; color = Color.BLACK
        }
        val gris = Paint().apply { style = Paint.Style.FILL; color = 0xFFD9D9D9.toInt() }

        fun caja(x: Float, y: Float, w: Float, h: Float, relleno: Paint? = null) {
            if (relleno != null) c.drawRect(x, y, x + w, y + h, relleno)
            c.drawRect(x, y, x + w, y + h, borde)
        }

        // ---- Cabecera
        val l = 29f
        val r = 553f
        c.txt("Antonio Barón Checa", l, 26f, firma)
        try {
            ctx.assets.open("logo.jpg").use { entrada ->
                val bmp = BitmapFactory.decodeStream(entrada)
                if (bmp != null) {
                    c.drawBitmap(bmp, null, RectF(268f, 6f, 348f, 44f), Paint(Paint.FILTER_BITMAP_FLAG))
                }
            }
        } catch (_: Exception) {
        }
        c.txt("C/Maestro García Fernández nº15", 353f, 24f, normal)
        c.txt("Móvil: 639709001", 388f, 44f, normal)
        c.txt("14550 MONTILLA (Córdoba)", 367f, 60f, normal)
        c.txt("N.º I.F", l, 44f, negrita)
        c.txt("30803204-V", 90f, 44f, negrita)
        c.txt("LICENCIA", l, 60f, negrita)
        c.txt("Nº16", 90f, 60f, negrita)

        // ---- Fecha / nº de factura
        caja(l, 93f, 124f, 15f); caja(l, 108f, 124f, 15f)
        caja(l, 93f, 61f, 15f); caja(l, 108f, 61f, 15f)
        c.txt("Fecha", l + 3f, 104f, negritaP)
        c.txt("Factura N.º", l + 3f, 119f, negritaP)
        val negritaV = paint(8f, Typeface.BOLD)
        c.txt(f.fecha, 121.5f, 104f, negritaV, Paint.Align.CENTER, 58f)
        c.txt(f.numero, 121.5f, 119f, negritaV, Paint.Align.CENTER, 58f)

        // ---- Cliente
        val cliente = listOf(
            "Sr/a. D. Dña" to f.sr, "DNI/CIF" to f.dni,
            "Domicilio" to f.domicilio, "Población" to f.poblacion
        )
        for ((i, par) in cliente.withIndex()) {
            val y = 93f + i * 15f
            c.txt(par.first, 219f, y, negrita)
            c.txt(par.second, 283f, y, normal, maxAncho = r - 283f)
        }

        // ---- Tabla
        val cols = floatArrayOf(29f, 88f, 329f, 388f, 469f, 553f)
        val titulos = listOf("Cantidad", "Concepto", "Precio/KM", "KM", "Importe")
        var arriba = 151f
        for (i in titulos.indices) {
            caja(cols[i], arriba, cols[i + 1] - cols[i], 16f, gris)
            c.txt(titulos[i], (cols[i] + cols[i + 1]) / 2f, arriba + 11.5f, negrita, Paint.Align.CENTER)
        }
        arriba += 16f
        val alto = 14.6f
        for (fila in 0 until 10) {
            val y = arriba + fila * alto
            for (i in 0 until 5) caja(cols[i], y, cols[i + 1] - cols[i], alto)
            if (fila < f.lineas.size) {
                val ln = f.lineas[fila]
                val b = y + 10.5f
                c.txt(numero(ln.cantidad), cols[1] - 3f, b, normal, Paint.Align.RIGHT)
                c.txt(ln.concepto, cols[1] + 3f, b, normal, maxAncho = cols[2] - cols[1] - 6f)
                c.txt(eur(ln.precio), cols[3] - 3f, b, normal, Paint.Align.RIGHT)
                c.txt(numero(ln.km), cols[4] - 3f, b, normal, Paint.Align.RIGHT)
                c.txt(eur(ln.importe), cols[5] - 3f, b, normal, Paint.Align.RIGHT)
            }
        }

        // ---- Totales
        val ty = arriba + 10 * alto
        val totales = listOf(
            Triple("Base imponible", eur(f.base), false),
            Triple("IVA", numero(f.iva) + " %", false),
            Triple("Total", eur(f.total), true)
        )
        for ((i, t) in totales.withIndex()) {
            val y = ty + i * alto
            caja(cols[3], y, cols[4] - cols[3], alto)
            caja(cols[4], y, cols[5] - cols[4], alto)
            c.txt(t.first, cols[3] + 3f, y + 10.5f, negrita)
            c.txt(t.second, cols[5] - 3f, y + 10.5f, if (t.third) negrita else normal, Paint.Align.RIGHT)
        }

        doc.finishPage(pagina)
        destino.outputStream().use { doc.writeTo(it) }
        doc.close()
    }
}
