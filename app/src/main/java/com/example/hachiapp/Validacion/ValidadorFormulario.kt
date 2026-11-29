package com.example.hachiapp.Validacion

import android.util.Patterns
import android.view.View
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class ValidadorFormulario(private val activity: AppCompatActivity) {

    private val errores = mutableListOf<String>()
    private var primerCampoInvalido: View? = null

    private fun error(campo: View, nombre: String, mensaje: String) {
        errores.add("$nombre: $mensaje")

        if (primerCampoInvalido == null) {
            primerCampoInvalido = campo
        }

        when (campo) {
            is EditText -> campo.error = mensaje
            is TextView -> campo.error = mensaje
            is Spinner -> (campo.selectedView as? TextView)?.error = mensaje
        }
    }

    // Validar campos obligatorios
    fun obligatorio(campo: EditText, nombre: String) {
        if (campo.text.toString().isBlank()) {
            error(campo, nombre, "es obligatorio")
        } else {
            campo.error = null
        }
    }

    // Validar correo electrónico
    fun correo(campo: EditText) {
        val valor = campo.text.toString().trim()

        when {
            valor.isEmpty() ->
                error(campo, "Correo electrónico", "es obligatorio")

            !Patterns.EMAIL_ADDRESS.matcher(valor).matches() ->
                error(campo, "Correo electrónico", "ingresa una dirección válida")

            else -> campo.error = null
        }
    }

    // Validar contraseña de registro

    fun contrasenaRegistro(campo: EditText) {
        val valor = campo.text.toString()
        val requisitos = mutableListOf<String>()

        if (valor.isBlank()) {
            error(campo, "Contraseña", "es obligatoria")
            return
        }

        if (valor.length < 6) {
            requisitos.add("Mínimo 6 caracteres")
        }

        if (!valor.any { it.isUpperCase() }) {
            requisitos.add("Una letra mayúscula")
        }

        if (!valor.any { it.isLowerCase() }) {
            requisitos.add("Una letra minúscula")
        }

        if (!valor.any { it.isDigit() }) {
            requisitos.add("Un número")
        }

        if (!valor.any { it in "*?.-!@#\$%&+_=" }) {
            requisitos.add("Un carácter especial")
        }

        if (valor.any { it.isWhitespace() }) {
            requisitos.add("No debe contener espacios")
        }

        if (requisitos.isNotEmpty()) {
            error(
                campo,
                "Contraseña",
                "Debe cumplir con:\n" + requisitos.joinToString("\n")
            )
        } else {
            campo.error = null
        }
    }


    // Validar teléfono
    fun telefono(campo: EditText) {
        val valor = campo.text.toString().trim()
        val digitos = valor.count { it.isDigit() }

        when {
            valor.isEmpty() ->
                error(campo, "Teléfono", "es obligatorio")

            !valor.matches(Regex("[+]?[0-9 ()-]+")) || digitos !in 10..11 ->
                error(campo, "Teléfono", "Escribe al menos 10 digitos")

            else -> campo.error = null
        }
    }

    // Validar listas desplegables
    fun opcion(campo: Spinner, nombre: String) {
        if (campo.selectedItemPosition <= 0) {
            error(campo, nombre, "selecciona una opción")
        } else {
            (campo.selectedView as? TextView)?.error = null
        }
    }

    // Validar selecciones como fecha y ubicación
    fun seleccion(
        campo: TextView,
        nombre: String,
        seleccionada: Boolean
    ) {
        if (!seleccionada) {
            error(campo, nombre, "debes seleccionarla")
        } else {
            campo.error = null
        }
    }

    // Mostrar errores e impedir el envío del formulario
    fun esValido(): Boolean {

        if (errores.isEmpty()) return true

        AlertDialog.Builder(activity)
            .setTitle("Revisa los campos obligatorios")
            .setMessage(errores.joinToString("\n") { "• $it" })
            .setPositiveButton("Corregir") { _, _ ->
                primerCampoInvalido?.requestFocus()
            }
            .show()

        return false
    }
}
