package org.factura

import android.app.Activity
import android.app.AlertDialog
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintManager
import android.provider.MediaStore
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {

    private val nLineas = 8

    private lateinit var fFecha: EditText
    private lateinit var fNumero: EditText
    private lateinit var fSr: EditText
    private lateinit var fDni: EditText
    private lateinit var fDomicilio: EditText
    private lateinit var fPoblacion: EditText
    private lateinit var fBase: EditText
    private lateinit var fIva: EditText
    private lateinit var fTotal: EditText

    private val cantidades = ArrayList<EditText>()
    private val conceptos = ArrayList<EditText>()
    private val precios = ArrayList<EditText>()
    private val kms = ArrayList<EditText>()
    private val importes = ArrayList<EditText>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "Factura Automática"
        setContentView(construirUi())
        calcular()
    }

    // ------------------------------------------------------------ interfaz
    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()

    private fun params() = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
        setMargins(0, dp(2), 0, dp(2))
    }

    private fun campo(
        pista: String, texto: String = "", numerico: Boolean = false, soloLectura: Boolean = false
    ): EditText = EditText(this).apply {
        hint = pista
        setText(texto)
        setSingleLine(true)
        inputType = if (numerico) {
            InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        } else {
            InputType.TYPE_CLASS_TEXT
        }
        setTextColor(Color.BLACK)
        setBackgroundColor(Color.WHITE)
        setPadding(dp(8), dp(10), dp(8), dp(10))
        textSize = 15f
        if (soloLectura) {
            isFocusable = false
            isFocusableInTouchMode = false
            isCursorVisible = false
            setBackgroundColor(0xFFE8E8E8.toInt())
        }
    }

    private fun EditText.alCambiar(accion: () -> Unit) {
        addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                accion()
            }
        })
    }

    private fun LinearLayout.fila(etiqueta: String, vista: View) {
        addView(TextView(this@MainActivity).apply {
            text = etiqueta
            setTextColor(0xFF333333.toInt())
            textSize = 13f
            setPadding(0, dp(6), 0, 0)
        })
        addView(vista, params())
    }

    private fun boton(texto: String, color: Int, accion: () -> Unit) = Button(this).apply {
        text = texto
        isAllCaps = false
        setTextColor(Color.WHITE)
        setBackgroundColor(color)
        setOnClickListener { accion() }
    }

    private fun construirUi(): View {
        val raiz = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFFF2F2F2.toInt())
        }
        val scroll = ScrollView(this)
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        scroll.addView(form)
        raiz.addView(scroll, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))

        fFecha = campo("Fecha", SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date()))
        fNumero = campo("Factura Nº", numerico = true)
        fSr = campo("Sr/a.")
        fDni = campo("DNI/CIF")
        fDomicilio = campo("Domicilio")
        fPoblacion = campo("Población")
        form.fila("Fecha", fFecha)
        form.fila("Factura Nº", fNumero)
        form.fila("Sr/a.", fSr)
        form.fila("DNI/CIF", fDni)
        form.fila("Domicilio", fDomicilio)
        form.fila("Población", fPoblacion)

        form.addView(TextView(this).apply {
            text = "Líneas (Importe = Precio/KM × KM)"
            setTextColor(0xFF333333.toInt())
            textSize = 13f
            setPadding(0, dp(14), 0, dp(2))
        })
        for (i in 0 until nLineas) {
            val con = campo("Concepto ${i + 1}")
            val c = campo("Cant.", numerico = true)
            val p = campo("Precio/KM", numerico = true)
            val k = campo("KM", numerico = true)
            val im = campo("Importe", soloLectura = true)
            val linea = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (v in listOf(c, p, k, im)) {
                linea.addView(v, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply {
                    setMargins(0, 0, dp(3), 0)
                })
            }
            form.addView(con, params())
            form.addView(linea, params())
            conceptos.add(con); cantidades.add(c); precios.add(p); kms.add(k); importes.add(im)
        }

        fBase = campo("Base imponible", soloLectura = true)
        fIva = campo("IVA (%)", "10", numerico = true)
        fTotal = campo("Total", soloLectura = true)
        form.fila("Base imponible", fBase)
        form.fila("IVA (%)", fIva)
        form.fila("Total", fTotal)

        // Recalcular automáticamente al escribir precio, km o IVA
        for (e in precios + kms + listOf(fIva)) e.alCambiar { calcular() }

        val barra = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        val botones = listOf(
            boton("Calcular", 0xFF4CAF50.toInt()) { calcular() },
            boton("Guardar", 0xFF2196F3.toInt()) { guardar() },
            boton("Imprimir", 0xFF9C27B0.toInt()) { imprimir() },
            boton("Salir", 0xFFF44336.toInt()) { salir() }
        )
        for (b in botones) {
            barra.addView(b, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply {
                setMargins(dp(2), 0, dp(2), 0)
            })
        }
        raiz.addView(barra, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        return raiz
    }

    // -------------------------------------------------------------- cálculo
    private fun valor(e: EditText): Double =
        e.text.toString().trim().replace(',', '.').toDoubleOrNull() ?: 0.0

    private fun dos(v: Double) = String.format(Locale.US, "%.2f", v)

    private fun calcular() {
        var total = 0.0
        for (i in 0 until nLineas) {
            val imp = valor(precios[i]) * valor(kms[i])
            importes[i].setText(dos(imp))
            total += imp
        }
        fBase.setText(dos(total))
        fTotal.setText(dos(total + total * valor(fIva) / 100))
    }

    private fun leerFactura(): Factura {
        calcular()
        val lineas = ArrayList<Linea>()
        for (i in 0 until nLineas) {
            val c = cantidades[i].text.toString().trim()
            val con = conceptos[i].text.toString().trim()
            val p = precios[i].text.toString().trim()
            val k = kms[i].text.toString().trim()
            if (c.isEmpty() && con.isEmpty() && p.isEmpty() && k.isEmpty()) continue
            val pv = valor(precios[i])
            val kv = valor(kms[i])
            lineas.add(Linea(valor(cantidades[i]), con, pv, kv, pv * kv))
        }
        return Factura(
            fecha = fFecha.text.toString().trim(),
            numero = fNumero.text.toString().trim().ifEmpty { "000" },
            sr = fSr.text.toString().trim(),
            dni = fDni.text.toString().trim(),
            domicilio = fDomicilio.text.toString().trim(),
            poblacion = fPoblacion.text.toString().trim(),
            lineas = lineas,
            base = valor(fBase),
            iva = valor(fIva),
            total = valor(fTotal)
        )
    }

    // -------------------------------------------------------------- guardar
    private fun archivoPdf(numero: String): File {
        val dir = File(filesDir, "facturas").apply { mkdirs() }
        return File(dir, "factura_" + numero.replace(Regex("[^A-Za-z0-9_-]"), "_") + ".pdf")
    }

    private fun guardar() {
        try {
            val f = leerFactura()
            val pdf = archivoPdf(f.numero)
            if (pdf.exists()) {
                confirmar("Confirmar", "La factura ${f.numero} ya existe.\n¿Quieres sobrescribirla?") {
                    generar(f, pdf, null)
                }
            } else {
                generar(f, pdf, null)
            }
        } catch (e: Exception) {
            aviso("Error", "No se pudo guardar:\n$e")
        }
    }

    private fun generar(f: Factura, pdf: File, despues: ((File) -> Unit)?) {
        try {
            PdfBuilder.crear(this, f, pdf)
        } catch (e: Exception) {
            aviso("Error", "No se pudo crear el PDF:\n$e")
            return
        }
        val enDescargas = copiarADescargas(pdf)
        if (despues != null) {
            despues(pdf)
        } else {
            aviso(
                "Éxito",
                if (enDescargas) "Factura guardada en PDF\nCarpeta: Descargas/Factura automatica"
                else "Factura guardada en PDF dentro de la app.\n(No se pudo copiar a Descargas; puedes imprimirla igualmente)"
            )
        }
    }

    /** Copia el PDF a Descargas/Factura automatica (sin permisos, vía MediaStore). */
    private fun copiarADescargas(pdf: File): Boolean {
        return try {
            val rel = "Download/Factura automatica/"
            val col = MediaStore.Downloads.EXTERNAL_CONTENT_URI
            var uri: Uri? = null
            contentResolver.query(
                col, arrayOf(MediaStore.MediaColumns._ID),
                "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH}=?",
                arrayOf(pdf.name, rel), null
            )?.use { cur ->
                if (cur.moveToFirst()) uri = ContentUris.withAppendedId(col, cur.getLong(0))
            }
            if (uri == null) {
                val valores = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, pdf.name)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, rel)
                }
                uri = contentResolver.insert(col, valores)
            }
            val destino = uri ?: return false
            contentResolver.openOutputStream(destino, "wt")?.use { salida ->
                pdf.inputStream().use { it.copyTo(salida) }
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    // ------------------------------------------------------------- imprimir
    private fun imprimir() {
        val numero = fNumero.text.toString().trim()
        if (numero.isEmpty()) {
            aviso("Error", "Introduce número de factura")
            return
        }
        val pdf = archivoPdf(numero)
        if (pdf.exists()) {
            lanzarImpresion(pdf)
        } else {
            try {
                generar(leerFactura(), pdf) { lanzarImpresion(it) }
            } catch (e: Exception) {
                aviso("Error", e.toString())
            }
        }
    }

    private fun lanzarImpresion(pdf: File) {
        try {
            val pm = getSystemService(Context.PRINT_SERVICE) as PrintManager
            val atributos = PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                .build()
            pm.print(pdf.name, PdfPrintAdapter(pdf, pdf.name), atributos)
        } catch (e: Exception) {
            aviso("Error", "No se pudo imprimir:\n$e")
        }
    }

    // ---------------------------------------------------------------- salir
    private fun salir() {
        confirmar("Salir", "¿Seguro que quieres salir?") { finish() }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        salir()
    }

    // --------------------------------------------------------------- avisos
    private fun aviso(titulo: String, mensaje: String) {
        AlertDialog.Builder(this)
            .setTitle(titulo)
            .setMessage(mensaje)
            .setPositiveButton("Aceptar", null)
            .show()
    }

    private fun confirmar(titulo: String, mensaje: String, si: () -> Unit) {
        AlertDialog.Builder(this)
            .setTitle(titulo)
            .setMessage(mensaje)
            .setPositiveButton("Sí") { _, _ -> si() }
            .setNegativeButton("No", null)
            .show()
    }
}
