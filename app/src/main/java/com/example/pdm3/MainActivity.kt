package com.example.pdm3

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.speech.tts.TextToSpeech
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.*


class MainActivity : ComponentActivity() {

    private lateinit var tvTitle: TextView
    private lateinit var tvRecognizedText: TextView
    private lateinit var btnCaptura: Button
    private lateinit var btnLer: Button
    private lateinit var imageView: ImageView
    private lateinit var tts: TextToSpeech

    private lateinit var database: DatabaseReference

    private val REQUEST_IMAGE_PICK = 1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvTitle = findViewById(R.id.tvTitulo)
        tvRecognizedText = findViewById(R.id.tvRecognizedText)
        btnCaptura = findViewById(R.id.btnCaptura)
        btnLer = findViewById(R.id.btnLer)
        imageView = findViewById(R.id.imageView)

        // Inicializa Firebase Database
        database = FirebaseDatabase.getInstance().reference

        // TextToSpeech
        tts = TextToSpeech(this) { status ->
            if (status != TextToSpeech.SUCCESS) {
                Toast.makeText(this, "Erro ao inicializar TTS", Toast.LENGTH_SHORT).show()
            } else {
                tts.language = Locale.getDefault()
                tts.setSpeechRate(1.0f)
            }
        }

        // Selecionar imagem da galeria
        btnCaptura.setOnClickListener {
            val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
            startActivityForResult(intent, REQUEST_IMAGE_PICK)
        }

        // Ler o texto reconhecido
        btnLer.setOnClickListener {
            val texto = tvRecognizedText.text?.toString().orEmpty()
            if (texto.isBlank()) {
                Toast.makeText(this, "Nenhum texto para ler.", Toast.LENGTH_SHORT).show()
            } else {
                tts.speak(texto, TextToSpeech.QUEUE_FLUSH, null, "ocr_read")
            }
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == REQUEST_IMAGE_PICK && resultCode == RESULT_OK && data != null) {
            val imageUri: Uri? = data.data
            if (imageUri != null) {
                contentResolver.openInputStream(imageUri)?.use { input ->
                    val bitmap = BitmapFactory.decodeStream(input)
                    imageView.setImageBitmap(bitmap)

                    val image = InputImage.fromBitmap(bitmap, 0)
                    val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

                    recognizer.process(image)
                        .addOnSuccessListener { visionText ->
                            val recognizedText = visionText.text
                            tvRecognizedText.text = recognizedText

                            // Salva no Firebase Realtime Database
                            salvarTextoNoFirebase(recognizedText)
                        }
                        .addOnFailureListener { e ->
                            tvRecognizedText.text = "ERRO: ${e.message}"
                        }
                }
            }
        }
    }

    private fun salvarTextoNoFirebase(texto: String) {
        if (texto.isNotBlank()) {
            val id = database.push().key // gera um ID único
            if (id != null) {
                database.child("textosReconhecidos").child(id).setValue(texto)
                    .addOnSuccessListener {
                        Toast.makeText(this, "Texto salvo no Firebase!", Toast.LENGTH_SHORT).show()
                    }
                    .addOnFailureListener {
                        Toast.makeText(this, "Erro ao salvar texto!", Toast.LENGTH_SHORT).show()
                    }
            }
        }
    }

    override fun onDestroy() {
        tts.shutdown()
        super.onDestroy()
    }
}
