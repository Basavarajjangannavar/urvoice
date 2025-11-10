package com.baja.urvoice.presentation.view.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.baja.urvoice.data.source.remote.DialogFlowHelper
import com.baja.urvoice.domain.model.ChatMessage
import com.baja.urvoice.ui.theme.LustForest
import com.baja.urvoice.ui.theme.Purple40
import com.baja.urvoice.ui.theme.UrvoiceTheme
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {

    private lateinit var speechRecognizer: SpeechRecognizer
    private lateinit var recognizerIntent: Intent

    private val chatMessages = mutableStateListOf<ChatMessage>()
    private var isListening by mutableStateOf(false)

    private lateinit var textToSpeech: TextToSpeech

    private val dialogFlowHelper: DialogFlowHelper by lazy { DialogFlowHelper() }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            UrvoiceTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .background(Color.DarkGray)
                    ) {

                        ChatBox(
                            modifier = Modifier.weight(1f),
                            messages = chatMessages
                        )

                        ControlPanel(
                            isListening = isListening,
                            startUrVoice = { startUrVoice() },
                            stopUrVoice = { stopUrVoice() }
                        )
                    }
                }
            }
        }
        callbacksUrVoice(this)
        initializeTextToSpeech()
    }

    override fun onStart() {
        super.onStart()
        Log.i("MainActivity", "onStart: ")
    }

    override fun onPause() {
        super.onPause()
        Log.i("MainActivity", "onPause: ")
    }

    override fun onStop() {
        super.onStop()
        Log.i("MainActivity", "onStop: ")
        speechRecognizer.destroy()
        textToSpeech.stop()
        textToSpeech.shutdown()
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.i("MainActivity", "onDestroy: ")
    }

    fun initializeTextToSpeech() {
        textToSpeech = TextToSpeech(this, this)
    }

    fun startUrVoice() {
        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            chatMessages.add(ChatMessage("Listening...", isFromUser = false))
            speechRecognizer.startListening(recognizerIntent)
            isListening = true
            textToSpeech.speak(chatMessages.last().text, TextToSpeech.QUEUE_FLUSH,null,null)
        } else {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 1)
        }
    }

    fun stopUrVoice() {
        speechRecognizer.stopListening()
        isListening = false
    }


    fun callbacksUrVoice(activity: Context) {
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(activity)
        recognizerIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        recognizerIntent.apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
        }

        speechRecognizer.setRecognitionListener(object : RecognitionListener {
            override fun onBeginningOfSpeech() {
                Log.d("SpeechRecognizer", "onBeginningOfSpeech")
            }

            override fun onBufferReceived(buffer: ByteArray?) {
                Log.d("SpeechRecognizer", "onBufferReceived : $buffer")
            }

            override fun onEndOfSpeech() {
                isListening = false
                Log.d("SpeechRecognizer", "onEndOfSpeech")
            }

            override fun onError(error: Int) {
                isListening = false
                chatMessages.add(
                    ChatMessage(
                        "Error: ${getErrorMessage(error)}",
                        isFromUser = false
                    )
                )
                Log.d("SpeechRecognizer", "onError : $error")
            }

            override fun onEvent(eventType: Int, params: Bundle?) {
                Log.d("SpeechRecognizer", "onEvent : $eventType , $params")
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partialData =
                    partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                if (!partialData.isNullOrEmpty()) {
                    chatMessages.add(ChatMessage(partialData[0], isFromUser = true))
                    Log.d("SpeechRecognizer", "onPartialResults : ${partialData[0]}")
                }
            }

            override fun onReadyForSpeech(params: Bundle?) {
                Log.d("SpeechRecognizer", "onReadyForSpeech : $params")
            }

            override fun onResults(results: Bundle?) {
                Log.d("SpeechRecognizer", "onResults : $results")

                val spokeWords = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                if (!spokeWords.isNullOrEmpty()) {
                    chatMessages.add(ChatMessage(spokeWords[0], isFromUser = true))
                    getBotResponse(spokeWords[0])
                    Log.d("SpeechRecognizer", "onResults : ${spokeWords[0]}")
                }
            }

            override fun onRmsChanged(rmsdB: Float) {
                Log.d("SpeechRecognizer", "onRmsChanged : $rmsdB")
            }
        })
    }

    private fun getErrorMessage(errorCode: Int): String {
        return when (errorCode) {
            SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
            SpeechRecognizer.ERROR_CLIENT -> "Client side error"
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Insufficient permissions"
            SpeechRecognizer.ERROR_NETWORK -> "Network error"
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network timeout"
            SpeechRecognizer.ERROR_NO_MATCH -> "No match found"
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "RecognitionService busy"
            SpeechRecognizer.ERROR_SERVER -> "Error from server"
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech input"
            else -> "Unknown error"
        }
    }

    fun getBotResponse(userMessage: String) {
        lifecycleScope.launch {
            val response = dialogFlowHelper.sendMessageToDialogflow(this@MainActivity, userMessage)
            chatMessages.add(ChatMessage(response, isFromUser = false))
            textToSpeech.speak(response, TextToSpeech.QUEUE_FLUSH, null, null)
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            textToSpeech.setPitch(1.2f)
            textToSpeech.setSpeechRate(1.0f)
            val language = textToSpeech.setLanguage(Locale.US)
            if (language == TextToSpeech.LANG_MISSING_DATA || language == TextToSpeech.LANG_NOT_SUPPORTED)
                Log.i("MainActivity", "onInit: Language not supported")
            else
                Log.i("MainActivity", "onInit: Language supported")
        } else {
            Log.i("MainActivity", "onInit: Initialization failed")
        }
    }
}

@Composable
fun ControlPanel(isListening: Boolean, startUrVoice: () -> Unit, stopUrVoice: () -> Unit){
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Transparent)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
    ){
        Button(
            onClick = startUrVoice,
            enabled = !isListening
        ) {
            Text(text = "Start")
        }
        Button(
            onClick = stopUrVoice,
            enabled = isListening
        ) {
            Text(text = "Stop")
        }
    }
}


@Composable
fun ChatBox(modifier: Modifier = Modifier, messages: List<ChatMessage>){
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size){
        listState.animateScrollToItem(index = messages.size)
    }

    LazyColumn(
        modifier = modifier,
        state = listState,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(messages) { messages ->
            MessageBubble(messages)
            Log.i("ChatBox", "ChatBox: $messages")
        }
    }
}

@Composable
fun MessageBubble(messages: ChatMessage) {
    val background = if (messages.isFromUser) Purple40 else LustForest
    val horizontalArrangement = if (messages.isFromUser) Arrangement.End else Arrangement.Start

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = horizontalArrangement
    ){
        Box(modifier = Modifier
            .fillMaxWidth(0.8f)
            .background(background, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 10.dp)
        ){
            Text(
                text = messages.text,
                color = Color.White,
                fontSize = 16.sp
            )
        }
    }
}
