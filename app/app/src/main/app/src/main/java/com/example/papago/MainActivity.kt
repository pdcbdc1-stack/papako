package com.example.papago

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import java.util.Locale

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var inputText: EditText
    private lateinit var resultText: TextView
    private lateinit var statusText: TextView
    private var translator: Translator? = null
    private var tts: TextToSpeech? = null
    private var isKoToZh = true

    private val speechLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                inputText.setText(spoken)
                translateText(spoken)
            }
        }
    }

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startSpeechRecognition()
        else Toast.makeText(this, "마이크 권한이 필요합니다.", Toast.LENGTH_SHORT).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 40, 40, 40)
        }

        statusText = TextView(this).apply {
            text = "한국어 → 중국어 (오프라인 모델 준비 중...)"
            textSize = 14f
        }

        val switchBtn = Button(this).apply {
            text = "번역 방향 전환 (한↔중)"
            setOnClickListener {
                isKoToZh = !isKoToZh
                setupTranslator()
            }
        }

        inputText = EditText(this).apply {
            hint = "번역할 내용을 입력하거나 음성 버튼을 누르세요"
            minLines = 3
        }

        val micBtn = Button(this).apply {
            text = "음성으로 말하기"
            setOnClickListener {
                if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.RECORD_AUDIO)
                    == PackageManager.PERMISSION_GRANTED
                ) {
                    startSpeechRecognition()
                } else {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
        }

        val translateBtn = Button(this).apply {
            text = "번역하기"
            setOnClickListener {
                val text = inputText.text.toString()
                if (text.isNotBlank()) translateText(text)
            }
        }

        resultText = TextView(this).apply {
            text = "번역 결과가 여기에 표시됩니다."
            textSize = 20f
            setPadding(0, 32, 0, 32)
        }

        val speakBtn = Button(this).apply {
            text = "번역 결과 읽어주기"
            setOnClickListener {
                val translated = resultText.text.toString()
                if (translated.isNotBlank()) {
                    tts?.language = if (isKoToZh) Locale.SIMPLIFIED_CHINESE else Locale.KOREAN
                    tts?.speak(translated, TextToSpeech.QUEUE_FLUSH, null, null)
                }
            }
        }

        layout.addView(statusText)
        layout.addView(switchBtn)
        layout.addView(inputText)
        layout.addView(micBtn)
        layout.addView(translateBtn)
        layout.addView(resultText)
        layout.addView(speakBtn)

        val scrollView = ScrollView(this).apply { addView(layout) }
        setContentView(scrollView)

        setupTranslator()
    }

    private fun setupTranslator() {
        translator?.close()
        val source = if (isKoToZh) TranslateLanguage.KOREAN else TranslateLanguage.CHINESE
        val target = if (isKoToZh) TranslateLanguage.CHINESE else TranslateLanguage.KOREAN
        statusText.text = if (isKoToZh) "한국어 → 중국어 (모델 확인 중...)" else "중국어 → 한국어 (모델 확인 중...)"

        val options = TranslatorOptions.Builder()
            .setSourceLanguage(source)
            .setTargetLanguage(target)
            .build()

        translator = Translation.getClient(options)
        val conditions = DownloadConditions.Builder().build()

        translator?.downloadModelIfNeeded(conditions)
            ?.addOnSuccessListener {
                statusText.text = if (isKoToZh) "한국어 → 중국어 (준비 완료)" else "중국어 → 한국어 (준비 완료)"
            }
            ?.addOnFailureListener { e ->
                statusText.text = "모델 다운로드 실패: ${e.message}"
            }
    }

    private fun translateText(text: String) {
        translator?.translate(text)
            ?.addOnSuccessListener { translated ->
                resultText.text = translated
            }
            ?.addOnFailureListener { e ->
                resultText.text = "번역 실패: ${e.message}"
            }
    }

    private fun startSpeechRecognition() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE,
                if (isKoToZh) "ko-KR" else "zh-CN"
            )
        }
        try {
            speechLauncher.launch(intent)
        } catch (e: Exception) {
            Toast.makeText(this, "음성 인식을 사용할 수 없습니다.", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onInit(status: Int) {}

    override fun onDestroy() {
        translator?.close()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
