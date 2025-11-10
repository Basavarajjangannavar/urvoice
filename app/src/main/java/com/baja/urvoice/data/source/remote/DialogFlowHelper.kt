package com.baja.urvoice.data.source.remote

import android.content.Context
import android.util.Log
import com.google.api.gax.core.FixedCredentialsProvider
import com.google.auth.oauth2.GoogleCredentials
import com.google.cloud.dialogflow.v2.QueryInput
import com.google.cloud.dialogflow.v2.SessionName
import com.google.cloud.dialogflow.v2.SessionsClient
import com.google.cloud.dialogflow.v2.SessionsSettings
import com.google.cloud.dialogflow.v2.TextInput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

class DialogFlowHelper {

    suspend fun sendMessageToDialogflow(context: Context, query: String): String {
        return withContext(Dispatchers.IO) {
            try {
                val stream = context.assets.open("dialogflow_credentials.json")
                val credential = GoogleCredentials.fromStream(stream)
                val settings = SessionsSettings.newBuilder()
                    .setCredentialsProvider(FixedCredentialsProvider.create(credential))
                    .build()

                val sessionClient = SessionsClient.create(settings)
                val session = SessionName.of(credential.projectId, UUID.randomUUID().toString())

                val textInput =
                    TextInput.newBuilder().setText(query).setLanguageCode("en-US").build()

                val queryInput = QueryInput.newBuilder().setText(textInput).build()

                val response = sessionClient.detectIntent(session, queryInput)
                val botReply = response.queryResult.fulfillmentText

                sessionClient.close()
                Log.d("DialogFlowHelper", "Bot reply: $botReply")
                botReply
            } catch (e: Exception) {
                Log.e("DialogFlowHelper", "Error reading credentials file: ${e.message}")
                "Error reading credentials file: ${e.message}"
            }
        }
    }
}