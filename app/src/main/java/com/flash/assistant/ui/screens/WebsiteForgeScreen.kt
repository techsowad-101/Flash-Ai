package com.flash.assistant.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ViewQuilt
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.flash.assistant.ui.components.WebsiteForgeReactor
import com.flash.assistant.ui.forge.WebsiteTemplate
import com.flash.assistant.ui.forge.WebsiteTemplates
import com.flash.assistant.ui.theme.DarkBg
import com.flash.assistant.ui.theme.ElectricPurple
import com.flash.assistant.ui.theme.NeonCyan

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebsiteForgeScreen(
    initialPrompt: String? = null
) {
    val context = LocalContext.current
    var promptInput by remember { mutableStateOf(initialPrompt ?: "") }
    var currentHtml by remember { mutableStateOf(WebsiteTemplates.CYBER_PORTFOLIO.htmlContent) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var isForging by remember { mutableStateOf(false) }

    LaunchedEffect(initialPrompt) {
        if (!initialPrompt.isNullOrBlank()) {
            promptInput = initialPrompt
            currentHtml = WebsiteTemplates.generateCustomHtml(initialPrompt)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBg)
            .testTag("website_forge_screen")
    ) {
        TopAppBar(
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Code,
                        contentDescription = "Website Forge",
                        tint = NeonCyan
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Website Forge",
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            },
            actions = {
                IconButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Website Code", currentHtml))
                        Toast.makeText(context, "Code copied to clipboard!", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.testTag("copy_html_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Copy Code",
                        tint = NeonCyan
                    )
                }

                IconButton(
                    onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/html"
                            putExtra(Intent.EXTRA_SUBJECT, "Forged Website Code")
                            putExtra(Intent.EXTRA_TEXT, currentHtml)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share Website Code"))
                    },
                    modifier = Modifier.testTag("share_html_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Share",
                        tint = ElectricPurple
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF0E0C1C))
        )

        // Reactor & Generator Bar
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF131028)),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2C2454)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WebsiteForgeReactor(
                    isForging = isForging,
                    size = 54.dp
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    OutlinedTextField(
                        value = promptInput,
                        onValueChange = { promptInput = it },
                        placeholder = { Text("Describe website (e.g. AI SaaS, Cyber Store)...", fontSize = 12.sp) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("forge_prompt_input"),
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = Color(0xFF382D64),
                            focusedContainerColor = Color(0xFF1B1638),
                            unfocusedContainerColor = Color(0xFF1B1638)
                        )
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Button(
                    onClick = {
                        if (promptInput.isNotBlank()) {
                            isForging = true
                            currentHtml = WebsiteTemplates.generateCustomHtml(promptInput)
                            isForging = false
                            selectedTab = 0 // switch to preview
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                    modifier = Modifier.testTag("forge_submit_button")
                ) {
                    Text("Forge", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }

        // Tabs (Preview, Code Editor, Templates)
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = Color(0xFF0E0C1C),
            contentColor = NeonCyan,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                    color = NeonCyan,
                    height = 3.dp
                )
            }
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Live Preview", fontWeight = FontWeight.Bold) },
                icon = { Icon(Icons.Default.Visibility, contentDescription = "Preview", modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("tab_preview")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Code Editor", fontWeight = FontWeight.Bold) },
                icon = { Icon(Icons.Default.Code, contentDescription = "Code", modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("tab_editor")
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Templates", fontWeight = FontWeight.Bold) },
                icon = { Icon(Icons.Default.ViewQuilt, contentDescription = "Templates", modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("tab_templates")
            )
        }

        // Tab Content
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    // Live WebView Preview
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxSize(),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF281E48))
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    webViewClient = WebViewClient()
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.useWideViewPort = true
                                    settings.loadWithOverviewMode = true
                                    loadDataWithBaseURL(null, currentHtml, "text/html", "UTF-8", null)
                                }
                            },
                            update = { webView ->
                                webView.loadDataWithBaseURL(null, currentHtml, "text/html", "UTF-8", null)
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                1 -> {
                    // Code Editor Tab
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "HTML5 / CSS3 / JS Source Code",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.LightGray
                            )
                            Button(
                                onClick = {
                                    selectedTab = 0
                                    Toast.makeText(context, "Changes reloaded in Live Preview", Toast.LENGTH_SHORT).show()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricPurple),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Run", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Run Changes", fontSize = 12.sp)
                            }
                        }

                        OutlinedTextField(
                            value = currentHtml,
                            onValueChange = { currentHtml = it },
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("code_editor_text"),
                            textStyle = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                color = Color(0xFF80F5FF),
                                fontSize = 12.sp,
                                lineHeight = 16.sp
                            ),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color(0xFF090714),
                                unfocusedContainerColor = Color(0xFF090714),
                                focusedBorderColor = NeonCyan,
                                unfocusedBorderColor = Color(0xFF271F47)
                            )
                        )
                    }
                }
                2 -> {
                    // Templates Tab
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(WebsiteTemplates.ALL) { template ->
                            TemplateCard(
                                template = template,
                                onSelect = {
                                    currentHtml = template.htmlContent
                                    selectedTab = 0
                                    Toast.makeText(context, "Loaded \"${template.title}\"", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TemplateCard(
    template: WebsiteTemplate,
    onSelect: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF14102A)),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2C2454)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelect() }
            .testTag("template_card_${template.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = template.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = NeonCyan
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ElectricPurple.copy(alpha = 0.2f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ElectricPurple.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = template.category,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ElectricPurple,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = template.description,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.LightGray
            )

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onSelect,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E183E), contentColor = NeonCyan),
                modifier = Modifier.align(Alignment.End)
            ) {
                Text("Load Template", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
    }
}
