package com.example.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.data.PayrollSettings
import com.example.domain.MonthlySummary
import com.example.domain.ShiftCalculator
import com.example.ui.AiChatMessage
import com.example.ui.AiCoachUiState
import com.example.ui.theme.LocalLedgerColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiCoachSheet(
  monthTitle: String,
  activeJobFilterName: String,
  summary: MonthlySummary,
  settings: PayrollSettings,
  coachState: AiCoachUiState,
  messages: List<AiChatMessage>,
  onAskQuestion: (String) -> Unit,
  onClearChat: () -> Unit,
  onDismiss: () -> Unit,
) {
  BackHandler(onBack = onDismiss)
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val ledgerColors = LocalLedgerColors.current
  val listState = rememberLazyListState()
  var inputText by remember { mutableStateOf("") }

  val isBusy = coachState is AiCoachUiState.Loading || coachState is AiCoachUiState.Streaming

  LaunchedEffect(messages.size, coachState) {
    val targetIndex =
      messages.size +
        (if (coachState is AiCoachUiState.Streaming || coachState is AiCoachUiState.Loading || coachState is AiCoachUiState.Error) 1 else 0)
    if (targetIndex > 0) {
      listState.animateScrollToItem(targetIndex - 1)
    }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 20.dp)
          .padding(bottom = 16.dp)
          .navigationBarsPadding()
          .imePadding(),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          Box(
            modifier =
              Modifier.size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Outlined.AutoAwesome,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
          }
          Spacer(modifier = Modifier.width(10.dp))
          Column {
            Text(
              text = "Shift Tracker AI",
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text =
                "$monthTitle · $activeJobFilterName · ${ShiftCalculator.formatHours(summary.totalHours)}h (${ShiftCalculator.formatCurrency(summary.estimatedGrossPay, settings.currencySymbol)})",
              style = MaterialTheme.typography.labelMedium,
              color = ledgerColors.subtleText,
            )
          }
        }
        if (messages.isNotEmpty()) {
          IconButton(
            onClick = onClearChat,
            modifier = Modifier.size(48.dp).testTag("ai_clear_chat_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.DeleteOutline,
              contentDescription = "Clear AI conversation",
              tint = ledgerColors.subtleText,
            )
          }
        }
      }

      // Starter prompts
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        val quickPrompts =
          listOf(
            "Summarize my month & pay pacing" to "Monthly Insights",
            "Analyze my overtime & highest-paying job" to "Rate & OT Check",
            "How many more hours do I need to reach ${settings.currencySymbol}1,500 this month?" to "Goal Planner",
            "Write a clean client timesheet invoice summary" to "Invoice Summary",
          )
        quickPrompts.forEach { (prompt, label) ->
          AssistChip(
            onClick = { if (!isBusy) onAskQuestion(prompt) },
            label = { Text(label, style = MaterialTheme.typography.labelMedium) },
          )
        }
      }

      // Conversation area
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, ledgerColors.cardBorder),
        modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp, max = 340.dp),
      ) {
        if (messages.isEmpty() && coachState is AiCoachUiState.Idle) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Icon(
              imageVector = Icons.Outlined.AutoAwesome,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(28.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text = "Ask about hours, overtime, client rates, or earnings goals",
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = "Tap a quick prompt above or type a question grounded in your synced shifts.",
              style = MaterialTheme.typography.bodySmall,
              color = ledgerColors.subtleText,
            )
          }
        } else {
          LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            items(items = messages, key = { it.id }) { msg ->
              AiMessageBubble(isUser = msg.isUser, text = msg.text)
            }

            when (coachState) {
              is AiCoachUiState.Loading -> {
                item(key = "ai_loading") {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(4.dp),
                  ) {
                    CircularProgressIndicator(
                      modifier = Modifier.size(16.dp),
                      strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                      text = "Analyzing your shift ledger...",
                      style = MaterialTheme.typography.bodySmall,
                      color = ledgerColors.subtleText,
                    )
                  }
                }
              }
              is AiCoachUiState.Streaming -> {
                item(key = "ai_streaming") {
                  AiMessageBubble(isUser = false, text = coachState.text)
                }
              }
              is AiCoachUiState.Error -> {
                item(key = "ai_error") {
                  Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth().testTag("ai_coach_error_banner"),
                  ) {
                    Text(
                      text = coachState.message,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.error,
                      modifier = Modifier.padding(12.dp),
                    )
                  }
                }
              }
              else -> Unit
            }
          }
        }
      }

      // Prompt input row
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = inputText,
          onValueChange = { inputText = it },
          placeholder = { Text("Ask Shift Tracker AI...") },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
          keyboardActions =
            KeyboardActions(
              onSend = {
                if (inputText.isNotBlank() && !isBusy) {
                  val prompt = inputText
                  inputText = ""
                  onAskQuestion(prompt)
                }
              }
            ),
          modifier = Modifier.weight(1f).testTag("ai_coach_input"),
        )
        FilledIconButton(
          onClick = {
            if (inputText.isNotBlank() && !isBusy) {
              val prompt = inputText
              inputText = ""
              onAskQuestion(prompt)
            }
          },
          enabled = inputText.isNotBlank() && !isBusy,
          modifier = Modifier.size(48.dp).clip(CircleShape).testTag("ai_coach_send_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Outlined.Send,
            contentDescription = "Send prompt to Shift Tracker AI",
          )
        }
      }
    }
  }
}

@Composable
private fun AiMessageBubble(isUser: Boolean, text: String) {
  val ledgerColors = LocalLedgerColors.current
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
  ) {
    Surface(
      shape =
        RoundedCornerShape(
          topStart = 14.dp,
          topEnd = 14.dp,
          bottomStart = if (isUser) 14.dp else 4.dp,
          bottomEnd = if (isUser) 4.dp else 14.dp,
        ),
      color =
        if (isUser) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surface,
      border =
        if (isUser) null else BorderStroke(1.dp, ledgerColors.cardBorder),
      modifier = Modifier.fillMaxWidth(0.92f),
    ) {
      Text(
        text = text,
        style =
          MaterialTheme.typography.bodyMedium.copy(
            fontWeight = if (isUser) FontWeight.Medium else FontWeight.Normal
          ),
        color =
          if (isUser) MaterialTheme.colorScheme.onPrimaryContainer
          else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      )
    }
  }
}
