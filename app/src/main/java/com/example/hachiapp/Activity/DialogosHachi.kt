package com.example.hachiapp.Activity

import android.app.Activity
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.cardview.widget.CardView
import com.example.hachiapp.R

object DialogosHachi {

    // ================= TIPOS DE MENSAJES =================

    enum class Tipo {

        EXITO,
        ADVERTENCIA,
        ERROR,
        CONFIRMACION
    }

    // ================= MENSAJE DE ÉXITO =================

    fun exito(
        activity: Activity,
        titulo: String,
        mensaje: String,
        alAceptar: () -> Unit = {}
    ) {

        mostrar(
            activity = activity,
            tipo = Tipo.EXITO,
            titulo = titulo,
            mensaje = mensaje,
            textoBoton = "Aceptar",
            alAceptar = alAceptar
        )
    }

    // ================= MENSAJE DE ADVERTENCIA =================

    fun advertencia(
        activity: Activity,
        titulo: String,
        mensaje: String,
        alAceptar: () -> Unit = {}
    ) {

        mostrar(
            activity = activity,
            tipo = Tipo.ADVERTENCIA,
            titulo = titulo,
            mensaje = mensaje,
            textoBoton = "Entendido",
            alAceptar = alAceptar
        )
    }

    // ================= MENSAJE DE ERROR =================

    fun error(
        activity: Activity,
        titulo: String,
        mensaje: String,
        alAceptar: () -> Unit = {}
    ) {

        mostrar(
            activity = activity,
            tipo = Tipo.ERROR,
            titulo = titulo,
            mensaje = mensaje,
            textoBoton = "Aceptar",
            alAceptar = alAceptar
        )
    }

    // ================= MENSAJE DE CONFIRMACIÓN =================

    fun confirmar(
        activity: Activity,
        titulo: String,
        mensaje: String,
        textoBoton: String = "Confirmar",
        alConfirmar: () -> Unit
    ) {

        mostrar(
            activity = activity,
            tipo = Tipo.CONFIRMACION,
            titulo = titulo,
            mensaje = mensaje,
            textoBoton = textoBoton,
            mostrarCancelar = true,
            alAceptar = alConfirmar
        )
    }

    // ================= MOSTRAR VENTANA =================

    private fun mostrar(
        activity: Activity,
        tipo: Tipo,
        titulo: String,
        mensaje: String,
        textoBoton: String,
        mostrarCancelar: Boolean = false,
        alAceptar: () -> Unit = {}
    ) {

        activity.runOnUiThread {

            // Evitar mostrar ventanas en pantallas cerradas

            if (activity.isFinishing || activity.isDestroyed) {

                return@runOnUiThread
            }

            val vista = LayoutInflater.from(activity)
                .inflate(R.layout.dialog_mensaje_hachi, null)

            // ================= COMPONENTES =================

            val contenedor =
                vista.findViewById<LinearLayout>(
                    R.id.contenedorDialogo
                )

            val cardIcono =
                vista.findViewById<CardView>(
                    R.id.cardIconoDialogo
                )

            val icono =
                vista.findViewById<ImageView>(
                    R.id.imgIconoDialogo
                )

            val txtTitulo =
                vista.findViewById<TextView>(
                    R.id.txtTituloDialogo
                )

            val txtMensaje =
                vista.findViewById<TextView>(
                    R.id.txtMensajeDialogo
                )

            val btnAceptar =
                vista.findViewById<Button>(
                    R.id.btnAceptarDialogo
                )

            val btnCancelar =
                vista.findViewById<Button>(
                    R.id.btnCancelarDialogo
                )

            // ================= CONTENIDO =================

            txtTitulo.text = titulo

            txtMensaje.text = mensaje

            btnAceptar.text = textoBoton

            // ================= COLORES E ICONOS =================

            val colorPrincipal: Int
            val colorFondo: Int
            val recursoIcono: Int

            when (tipo) {

                Tipo.EXITO -> {

                    colorPrincipal =
                        Color.parseColor("#2E7D32")

                    colorFondo =
                        Color.parseColor("#E4F3E5")

                    recursoIcono =
                        android.R.drawable.checkbox_on_background
                }

                Tipo.ADVERTENCIA -> {

                    colorPrincipal =
                        Color.parseColor("#A35D00")

                    colorFondo =
                        Color.parseColor("#FFF0D1")

                    recursoIcono =
                        android.R.drawable.ic_dialog_alert
                }

                Tipo.ERROR -> {

                    colorPrincipal =
                        Color.parseColor("#C62828")

                    colorFondo =
                        Color.parseColor("#FBE7E7")

                    recursoIcono =
                        android.R.drawable.ic_delete
                }

                Tipo.CONFIRMACION -> {

                    colorPrincipal =
                        Color.parseColor("#1565C0")

                    colorFondo =
                        Color.parseColor("#E3F2FD")

                    recursoIcono =
                        android.R.drawable.ic_dialog_info
                }
            }

            // ================= FONDO REDONDEADO =================

            val densidad =
                activity.resources.displayMetrics.density

            val fondoDialogo = GradientDrawable()

            fondoDialogo.setColor(
                Color.parseColor("#FFF6EC")
            )

            fondoDialogo.cornerRadius =
                24f * densidad

            contenedor.background = fondoDialogo

            // ================= ESTILO DEL ICONO =================

            cardIcono.setCardBackgroundColor(
                colorFondo
            )

            icono.setImageResource(
                recursoIcono
            )

            icono.imageTintList =
                ColorStateList.valueOf(colorPrincipal)

            // ================= ESTILO DE BOTONES =================

            btnAceptar.backgroundTintList =
                ColorStateList.valueOf(colorPrincipal)

            btnAceptar.setTextColor(Color.WHITE)

            btnCancelar.backgroundTintList =
                ColorStateList.valueOf(
                    Color.parseColor("#EDD5B6")
                )

            btnCancelar.setTextColor(
                Color.parseColor("#70451F")
            )

            // Mostrar Cancelar únicamente cuando corresponda

            btnCancelar.visibility =
                if (mostrarCancelar) {

                    View.VISIBLE

                } else {

                    View.GONE
                }

            // ================= CREAR DIÁLOGO =================

            val dialogo = AlertDialog.Builder(activity)
                .setView(vista)
                .setCancelable(false)
                .create()

            // ================= ACCIÓN PRINCIPAL =================

            btnAceptar.setOnClickListener {

                dialogo.dismiss()

                alAceptar()
            }

            // ================= CANCELAR =================

            btnCancelar.setOnClickListener {

                dialogo.dismiss()
            }

            // ================= MOSTRAR =================

            dialogo.show()

            dialogo.window?.setBackgroundDrawable(
                ColorDrawable(Color.TRANSPARENT)
            )
        }
    }
}
