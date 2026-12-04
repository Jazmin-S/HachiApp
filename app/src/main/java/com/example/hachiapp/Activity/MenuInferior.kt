
package com.example.hachiapp.Activity

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import android.text.Editable
import android.text.TextWatcher
import androidx.appcompat.app.AlertDialog
import androidx.cardview.widget.CardView
import com.example.hachiapp.R
import com.example.hachiapp.models.Reporte
import com.google.firebase.firestore.FirebaseFirestore
import com.example.hachiapp.adapters.MascotaSeleccionAdapter
import androidx.core.content.ContextCompat

object MenuInferior {

    // ================= CONFIGURAR MENÚ =================

    fun configurar(activity: Activity, seccion: String) {

        val inicio =
            activity.findViewById<LinearLayout>(R.id.BtnInicio)

        val mapa =
            activity.findViewById<LinearLayout>(R.id.BtnMapa)

        val alertas =
            activity.findViewById<LinearLayout>(R.id.BtnAlertas)

        val historial =
            activity.findViewById<LinearLayout>(R.id.BtnHistorial)

        val reporte =
            activity.findViewById<LinearLayout>(R.id.BtnReporte)

        // Resaltar la sección activa

        cambiarEstilo(inicio, seccion == "inicio")
        cambiarEstilo(mapa, seccion == "mapa")
        cambiarEstilo(alertas, seccion == "alertas")
        cambiarEstilo(historial, seccion == "historial")

        // ================= NAVEGACIÓN =================

        inicio.setOnClickListener {

            if (seccion != "inicio") {
                navegar(activity, ActivityInicio::class.java)
            }
        }

        mapa.setOnClickListener {

            if (seccion != "mapa") {
                navegar(activity, ActivityMapa::class.java)
            }
        }

        alertas.setOnClickListener {

            if (seccion != "alertas") {
                navegar(activity, ActivityAlertas::class.java)
            }
        }

        historial.setOnClickListener {

            if (seccion != "historial") {
                navegar(activity, ActivityHistorial::class.java)
            }
        }

        // ================= BOTÓN CENTRAL =================

        reporte.setOnClickListener {

            mostrarOpcionesRegistro(activity)
        }
    }

    // ================= VENTANA DE REGISTRO =================

    private fun mostrarOpcionesRegistro(activity: Activity) {

        val vista = LayoutInflater.from(activity)
            .inflate(R.layout.dialog_registrar, null)

        val dialogo = AlertDialog.Builder(activity)
            .setView(vista)
            .create()

        val btnCrearReporte =
            vista.findViewById<CardView>(R.id.btnCrearReporte)

        val btnRegistrarAvistamiento =
            vista.findViewById<CardView>(
                R.id.btnRegistrarAvistamiento
            )

        val btnCancelar =
            vista.findViewById<Button>(R.id.btnCancelarRegistro)

        // Crear un reporte nuevo

        btnCrearReporte.setOnClickListener {

            dialogo.dismiss()

            val intent = Intent(
                activity,
                ActivityRegistroReporte::class.java
            )

            activity.startActivity(intent)
        }

        // Registrar avistamiento

        btnRegistrarAvistamiento.setOnClickListener {

            dialogo.dismiss()

            cargarMascotas(activity)
        }

        // Cancelar

        btnCancelar.setOnClickListener {

            dialogo.dismiss()
        }

        dialogo.show()

        dialogo.window?.setBackgroundDrawable(
            ColorDrawable(Color.TRANSPARENT)
        )
    }

    // ================= CONSULTAR MASCOTAS =================

    private fun cargarMascotas(activity: Activity) {

        val dialogoCarga = AlertDialog.Builder(activity)
            .setTitle("Registrar avistamiento")
            .setMessage("Cargando mascotas reportadas...")
            .setCancelable(true)
            .create()

        dialogoCarga.show()

        FirebaseFirestore.getInstance()
            .collection("reportes")
            .get()
            .addOnSuccessListener { documentos ->

                if (activity.isFinishing ||
                    activity.isDestroyed ||
                    !dialogoCarga.isShowing
                ) {
                    return@addOnSuccessListener
                }

                dialogoCarga.dismiss()

                val mascotas = mutableListOf<Reporte>()

                for (documento in documentos) {

                    val reporte = documento
                        .toObject(Reporte::class.java)
                        .copy(id = documento.id)

                    val estado = reporte.estadoMascota
                        .trim()
                        .lowercase()

                    // Solo mascotas que pueden recibir avistamientos

                    if (estado == "perdido" ||
                        estado == "visto"
                    ) {

                        mascotas.add(reporte)
                    }
                }

                if (mascotas.isEmpty()) {

                    AlertDialog.Builder(activity)
                        .setTitle("Sin mascotas disponibles")
                        .setMessage(
                            "Actualmente no hay mascotas perdidas o vistas."
                        )
                        .setPositiveButton("Aceptar", null)
                        .show()

                } else {

                    mostrarSelectorMascotas(
                        activity,
                        mascotas.sortedBy {
                            it.nombreMascota.lowercase()
                        }
                    )
                }
            }
            .addOnFailureListener {

                if (activity.isFinishing ||
                    activity.isDestroyed ||
                    !dialogoCarga.isShowing
                ) {
                    return@addOnFailureListener
                }

                dialogoCarga.dismiss()

                Toast.makeText(
                    activity,
                    "No se pudieron cargar las mascotas",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    // ================= SELECCIONAR MASCOTA =================


    private fun mostrarSelectorMascotas(
        activity: Activity,
        mascotas: List<Reporte>
    ) {

        val densidad =
            activity.resources.displayMetrics.density

        // ================= CONTENEDOR PRINCIPAL =================

        val contenedor = LinearLayout(activity)

        contenedor.orientation = LinearLayout.VERTICAL

        val padding = (16 * densidad).toInt()

        contenedor.setPadding(
            padding,
            padding,
            padding,
            padding
        )

        val fondoContenedor = GradientDrawable()

        fondoContenedor.setColor(
            Color.parseColor("#FFF6EC")
        )

        fondoContenedor.cornerRadius = 24f * densidad

        contenedor.background = fondoContenedor

        // ================= TÍTULO =================

        val titulo = TextView(activity)

        titulo.text = "Seleccionar mascota"

        titulo.textSize = 22f

        titulo.setTextColor(
            Color.parseColor("#2D1A00")
        )

        titulo.setTypeface(
            null,
            android.graphics.Typeface.BOLD
        )

        titulo.gravity = android.view.Gravity.CENTER

        contenedor.addView(titulo)

        // ================= DESCRIPCIÓN =================

        val descripcion = TextView(activity)

        descripcion.text = "¿Qué mascota has visto?"

        descripcion.textSize = 14f

        descripcion.setTextColor(
            Color.parseColor("#675443")
        )

        descripcion.gravity = android.view.Gravity.CENTER

        descripcion.setPadding(
            0,
            (5 * densidad).toInt(),
            0,
            (12 * densidad).toInt()
        )

        contenedor.addView(descripcion)

        // ================= BUSCADOR =================

        val buscador = EditText(activity)

        buscador.hint = "Buscar mascota..."

        buscador.textSize = 14f

        buscador.setSingleLine(true)

        buscador.setTextColor(
            Color.parseColor("#2D1A00")
        )

        buscador.setHintTextColor(
            Color.parseColor("#94765C")
        )

        val fondoBuscador = GradientDrawable()

        fondoBuscador.setColor(Color.WHITE)

        fondoBuscador.cornerRadius = 12f * densidad

        fondoBuscador.setStroke(
            densidad.toInt().coerceAtLeast(1),
            Color.parseColor("#EDD5B6")
        )

        buscador.background = fondoBuscador

        buscador.setPadding(
            padding,
            0,
            padding,
            0
        )

        val parametrosBuscador = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            (48 * densidad).toInt()
        )

        parametrosBuscador.bottomMargin =
            (10 * densidad).toInt()

        buscador.layoutParams = parametrosBuscador

        contenedor.addView(buscador)

        // ================= MENSAJE SIN RESULTADOS =================

        val mensajeVacio = TextView(activity)

        mensajeVacio.text = "No se encontraron mascotas."

        mensajeVacio.textSize = 14f

        mensajeVacio.setTextColor(
            Color.parseColor("#675443")
        )

        mensajeVacio.gravity =
            android.view.Gravity.CENTER

        mensajeVacio.visibility = View.GONE

        contenedor.addView(mensajeVacio)

        // ================= LISTA DE MASCOTAS =================

        val lista = ListView(activity)

        val alturaLista = minOf(
            (340 * densidad).toInt(),
            (activity.resources.displayMetrics.heightPixels * 0.42).toInt()
        )

        lista.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            alturaLista
        )

        lista.divider = null

        lista.dividerHeight = 0

        lista.isVerticalScrollBarEnabled = false

        lista.setPadding(2, 2, 2, 2)

        contenedor.addView(lista)

        // ================= NUEVO ADAPTADOR =================

        val mascotasFiltradas = mascotas.toMutableList()

        val adaptador = MascotaSeleccionAdapter(
            activity,
            mascotasFiltradas
        )

        lista.adapter = adaptador

        // ================= BOTÓN CANCELAR =================

        val btnCancelar = Button(activity)

        btnCancelar.text = "Cancelar"

        btnCancelar.isAllCaps = false

        btnCancelar.textSize = 14f

        btnCancelar.setTextColor(
            Color.parseColor("#70451F")
        )

        btnCancelar.setTypeface(
            null,
            android.graphics.Typeface.BOLD
        )

        val fondoCancelar = GradientDrawable()

        fondoCancelar.setColor(
            Color.parseColor("#EDD5B6")
        )

        fondoCancelar.cornerRadius = 12f * densidad

        btnCancelar.backgroundTintList = null

        btnCancelar.background = fondoCancelar

        val parametrosCancelar = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            (48 * densidad).toInt()
        )

        parametrosCancelar.topMargin =
            (12 * densidad).toInt()

        btnCancelar.layoutParams = parametrosCancelar

        contenedor.addView(btnCancelar)

        // ================= CREAR VENTANA =================

        val dialogo = AlertDialog.Builder(activity)
            .setView(contenedor)
            .create()

        contenedor.isFocusableInTouchMode = true

        contenedor.requestFocus()

        btnCancelar.setOnClickListener {

            dialogo.dismiss()
        }

        // ================= FILTRAR MASCOTAS =================

        buscador.addTextChangedListener(object : TextWatcher {

            override fun beforeTextChanged(
                s: CharSequence?,
                start: Int,
                count: Int,
                after: Int
            ) = Unit

            override fun onTextChanged(
                s: CharSequence?,
                start: Int,
                before: Int,
                count: Int
            ) {

                val texto = s?.toString()
                    .orEmpty()
                    .trim()
                    .lowercase()

                mascotasFiltradas.clear()

                mascotasFiltradas.addAll(

                    mascotas.filter { mascota ->

                        mascota.nombreMascota
                            .lowercase().contains(texto) ||

                                mascota.razaMascota
                                    .lowercase().contains(texto) ||

                                mascota.colorMascota
                                    .lowercase().contains(texto) ||

                                mascota.direccion
                                    .lowercase().contains(texto) ||

                                mascota.estadoMascota
                                    .lowercase().contains(texto)
                    }
                )

                adaptador.notifyDataSetChanged()

                mensajeVacio.visibility =
                    if (mascotasFiltradas.isEmpty()) {

                        View.VISIBLE

                    } else {

                        View.GONE
                    }
            }

            override fun afterTextChanged(
                s: Editable?
            ) = Unit
        })

        // ================= SELECCIONAR MASCOTA =================

        lista.setOnItemClickListener { _, _, posicion, _ ->

            val mascota = mascotasFiltradas[posicion]

            if (mascota.id.isBlank()) {

                Toast.makeText(
                    activity,
                    "No se pudo identificar la mascota",
                    Toast.LENGTH_SHORT
                ).show()

                return@setOnItemClickListener
            }

            dialogo.dismiss()

            val intent = Intent(
                activity,
                Activity_registro_avistamiento::class.java
            )

            intent.putExtra(
                "reporteId",
                mascota.id
            )

            intent.putExtra(
                "nombreMascota",
                mascota.nombreMascota
            )

            activity.startActivity(intent)
        }

        // ================= MOSTRAR VENTANA =================

        dialogo.show()

        dialogo.window?.setBackgroundDrawable(
            ColorDrawable(Color.TRANSPARENT)
        )

        dialogo.window?.setSoftInputMode(
            android.view.WindowManager.LayoutParams
                .SOFT_INPUT_STATE_ALWAYS_HIDDEN or
                    android.view.WindowManager.LayoutParams
                        .SOFT_INPUT_ADJUST_RESIZE
        )
    }


    // ================= INFORMACIÓN DE LA MASCOTA =================

    private fun obtenerNombreMascota(
        mascota: Reporte
    ): String {

        val nombre = mascota.nombreMascota
            .ifBlank { "Sin nombre" }

        val raza = mascota.razaMascota
            .ifBlank { "Raza no especificada" }

        val estado = mascota.estadoMascota

        val direccion = mascota.direccion
            .ifBlank { "Ubicación no especificada" }

        return "$nombre - $estado\n$raza\n$direccion"
    }

    // ================= ESTILO DEL MENÚ =================


// ================= ESTILO DEL MENÚ =================

    private fun cambiarEstilo(
        boton: LinearLayout,
        activo: Boolean
    ) {

        val contexto = boton.context
        val colorContenido: Int

        boton.isSelected = activo

        if (activo) {

            val fondo = GradientDrawable()

            fondo.setColor(
                ContextCompat.getColor(
                    contexto,
                    R.color.hachi_secundario
                )
            )

            fondo.cornerRadius = boton.resources.getDimension(
                R.dimen.hachi_boton_radio
            )

            boton.background = fondo

            colorContenido = ContextCompat.getColor(
                contexto,
                R.color.hachi_texto_principal
            )

        } else {

            boton.setBackgroundColor(Color.TRANSPARENT)

            colorContenido = ContextCompat.getColor(
                contexto,
                R.color.hachi_menu_inactivo
            )
        }

        for (i in 0 until boton.childCount) {

            val componente = boton.getChildAt(i)

            if (componente is ImageView) {
                componente.setColorFilter(colorContenido)
            }

            if (componente is TextView) {
                componente.setTextColor(colorContenido)
            }
        }
    }


    // ================= NAVEGACIÓN =================

    private fun navegar(
        activity: Activity,
        destino: Class<*>
    ) {

        val intent = Intent(activity, destino)

        intent.addFlags(
            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
        )

        activity.startActivity(intent)

        activity.overridePendingTransition(
            android.R.anim.fade_in,
            android.R.anim.fade_out
        )
    }
}
