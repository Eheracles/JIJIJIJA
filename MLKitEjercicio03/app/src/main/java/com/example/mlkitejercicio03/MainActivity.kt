package com.example.mlkitejercicio03

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

class MainActivity : AppCompatActivity() {

    // Views
    private lateinit var imageView: ImageView
    private lateinit var btnSeleccionar: Button
    private lateinit var tvTextoExtraido: TextView
    private lateinit var tvIdioma: TextView
    private lateinit var tvTextoOriginal: TextView
    private lateinit var tvTraduccion: TextView

    // Código para el picker de galería
    private val PICK_IMAGE_REQUEST = 100

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Vincular vistas
        imageView = findViewById(R.id.imageView)
        btnSeleccionar = findViewById(R.id.btnSeleccionar)
        tvTextoExtraido = findViewById(R.id.tvTextoExtraido)
        tvIdioma = findViewById(R.id.tvIdioma)
        tvTextoOriginal = findViewById(R.id.tvTextoOriginal)
        tvTraduccion = findViewById(R.id.tvTraduccion)

        // Listener del botón
        btnSeleccionar.setOnClickListener {
            abrirGaleria()
        }
    }

    // Abre la galería del dispositivo
    private fun abrirGaleria() {
        val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        startActivityForResult(intent, PICK_IMAGE_REQUEST)
    }

    // Recibe la imagen seleccionada
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == PICK_IMAGE_REQUEST && resultCode == Activity.RESULT_OK) {
            val uri: Uri = data?.data ?: return
            val bitmap = uriToBitmap(uri)
            imageView.setImageBitmap(bitmap)
            // Limpiar resultados anteriores
            limpiarResultados()
            // Iniciar el pipeline
            extraerTexto(bitmap)
        }
    }

    // Convierte URI a Bitmap compatible con todas las versiones
    private fun uriToBitmap(uri: Uri): Bitmap {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(contentResolver, uri)
            ImageDecoder.decodeBitmap(source)
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Images.Media.getBitmap(contentResolver, uri)
        }
    }

    // PASO A: Extraer texto con ML Kit Text Recognition
    private fun extraerTexto(bitmap: Bitmap) {
        val image = InputImage.fromBitmap(bitmap, 0)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

        recognizer.process(image)
            .addOnSuccessListener { visionText ->
                val textoExtraido = visionText.text
                if (textoExtraido.isEmpty()) {
                    Toast.makeText(this, "No se detectó texto en la imagen", Toast.LENGTH_SHORT).show()
                    return@addOnSuccessListener
                }
                // Mostrar texto extraído
                tvTextoExtraido.text = textoExtraido
                tvTextoOriginal.text = "Texto Original: $textoExtraido"
                // Continuar con detección de idioma
                detectarIdioma(textoExtraido)
            }
            .addOnFailureListener {
                Toast.makeText(this, "Error al extraer texto: ${it.message}", Toast.LENGTH_SHORT).show()
            }
    }

    // PASO B: Detectar idioma con ML Kit Language Identification
    private fun detectarIdioma(texto: String) {
        val languageIdentifier = LanguageIdentification.getClient()

        languageIdentifier.identifyLanguage(texto)
            .addOnSuccessListener { codigoIdioma ->
                if (codigoIdioma == "und") {
                    tvIdioma.text = "Idioma: No identificado"
                    return@addOnSuccessListener
                }
                val nombreIdioma = obtenerNombreIdioma(codigoIdioma)
                tvIdioma.text = "Idioma: $nombreIdioma"
                // Continuar con traducción
                traducirTexto(texto, codigoIdioma)
            }
            .addOnFailureListener {
                Toast.makeText(this, "Error al detectar idioma: ${it.message}", Toast.LENGTH_SHORT).show()
            }
    }

    // PASO C: Traducir al español con ML Kit Translation
    private fun traducirTexto(texto: String, codigoIdioma: String) {
        // Mapear código BCP-47 al código de ML Kit
        val idiomaOrigen = mapearIdiomaMLKit(codigoIdioma)

        // Si ya es español, no traducir
        if (idiomaOrigen == TranslateLanguage.SPANISH) {
            tvTraduccion.text = "Traducción: (ya está en español)"
            return
        }

        val options = TranslatorOptions.Builder()
            .setSourceLanguage(idiomaOrigen)
            .setTargetLanguage(TranslateLanguage.SPANISH)
            .build()

        val translator = Translation.getClient(options)

        // Descargar modelo si no está disponible
        translator.downloadModelIfNeeded()
            .addOnSuccessListener {
                translator.translate(texto)
                    .addOnSuccessListener { traduccion ->
                        tvTraduccion.text = "Traducción: $traduccion"
                    }
                    .addOnFailureListener {
                        tvTraduccion.text = "Error en traducción: ${it.message}"
                    }
            }
            .addOnFailureListener {
                Toast.makeText(this, "Error al descargar modelo: ${it.message}", Toast.LENGTH_SHORT).show()
            }
    }

    // Convierte código BCP-47 (ej: "en") al código de TranslateLanguage de ML Kit
    private fun mapearIdiomaMLKit(codigo: String): String {
        return when (codigo) {
            "en" -> TranslateLanguage.ENGLISH
            "fr" -> TranslateLanguage.FRENCH
            "de" -> TranslateLanguage.GERMAN
            "pt" -> TranslateLanguage.PORTUGUESE
            "it" -> TranslateLanguage.ITALIAN
            "ja" -> TranslateLanguage.JAPANESE
            "zh" -> TranslateLanguage.CHINESE
            "ko" -> TranslateLanguage.KOREAN
            "ar" -> TranslateLanguage.ARABIC
            "ru" -> TranslateLanguage.RUSSIAN
            "es" -> TranslateLanguage.SPANISH
            else -> TranslateLanguage.ENGLISH // fallback
        }
    }

    // Convierte código a nombre legible
    private fun obtenerNombreIdioma(codigo: String): String {
        return when (codigo) {
            "en" -> "Inglés"
            "es" -> "Español"
            "fr" -> "Francés"
            "de" -> "Alemán"
            "pt" -> "Portugués"
            "it" -> "Italiano"
            "ja" -> "Japonés"
            "zh" -> "Chino"
            "ko" -> "Coreano"
            "ar" -> "Árabe"
            "ru" -> "Ruso"
            else -> "Desconocido ($codigo)"
        }
    }

    private fun limpiarResultados() {
        tvTextoExtraido.text = "-"
        tvIdioma.text = "Idioma: -"
        tvTextoOriginal.text = "Texto Original: -"
        tvTraduccion.text = "Traducción: -"
    }
}