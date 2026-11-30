package com.flash.assistant.ui.forge

data class WebsiteTemplate(
    val id: String,
    val title: String,
    val category: String,
    val description: String,
    val htmlContent: String
)

object WebsiteTemplates {

    val CYBER_PORTFOLIO = WebsiteTemplate(
        id = "cyber_portfolio",
        title = "Neon Cyber Portfolio",
        category = "Portfolio",
        description = "Futuristic developer portfolio with purple glow and cyan neon typography.",
        htmlContent = """
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>Flash AI Developer</title>
  <style>
    * { margin:0; padding:0; box-sizing:border-box; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; }
    body { background: #090814; color: #FFFFFF; min-height: 100vh; padding: 24px; display: flex; flex-direction: column; align-items: center; }
    .badge { background: rgba(0, 229, 255, 0.15); border: 1px solid #00E5FF; color: #00E5FF; padding: 6px 14px; border-radius: 999px; font-size: 12px; font-weight: 600; letter-spacing: 1px; margin-bottom: 16px; text-transform: uppercase; }
    h1 { font-size: 32px; font-weight: 800; background: linear-gradient(135deg, #00E5FF 0%, #A855F7 100%); -webkit-background-clip: text; -webkit-text-fill-color: transparent; text-align: center; margin-bottom: 8px; }
    p.lead { color: #A09EB5; text-align: center; font-size: 15px; max-width: 420px; line-height: 1.5; margin-bottom: 28px; }
    .grid { display: grid; grid-template-columns: 1fr; gap: 16px; width: 100%; max-width: 500px; }
    .card { background: #120E24; border: 1px solid rgba(124, 77, 255, 0.3); border-radius: 18px; padding: 20px; box-shadow: 0 8px 24px rgba(0,0,0,0.4); transition: transform 0.2s; }
    .card:hover { transform: translateY(-3px); border-color: #00E5FF; }
    .card-title { font-size: 18px; font-weight: 700; color: #00E5FF; margin-bottom: 6px; }
    .card-desc { font-size: 13px; color: #8C89A4; line-height: 1.4; margin-bottom: 12px; }
    .tags { display: flex; gap: 8px; flex-wrap: wrap; }
    .tag { background: #1F183D; color: #D8B4FE; font-size: 11px; padding: 4px 10px; border-radius: 8px; }
    .btn { background: linear-gradient(90deg, #00E5FF, #7C4DFF); color: #000; font-weight: 700; padding: 14px 28px; border-radius: 14px; border: none; cursor: pointer; margin-top: 28px; font-size: 15px; box-shadow: 0 4px 20px rgba(0, 229, 255, 0.4); }
  </style>
</head>
<body>
  <div class="badge">Forged by Flash AI</div>
  <h1>Alex Vance</h1>
  <p class="lead">Senior AI Systems Architect & Full-Stack Engineer crafting next-generation mobile neural experiences.</p>
  
  <div class="grid">
    <div class="card">
      <div class="card-title">⚡ Flash Neural Engine</div>
      <div class="card-desc">Real-time full-duplex speech synthesis running at 24kHz with sub-200ms latency.</div>
      <div class="tags"><span class="tag">Kotlin</span><span class="tag">Compose</span><span class="tag">Gemini</span></div>
    </div>
    <div class="card">
      <div class="card-title">🌐 Cyber Reactor Studio</div>
      <div class="card-desc">GPU accelerated canvas renderer with dynamic particle physics and neon glow pipelines.</div>
      <div class="tags"><span class="tag">WebGPU</span><span class="tag">Shaders</span><span class="tag">M3</span></div>
    </div>
  </div>

  <button class="btn" onclick="alert('Flash AI portfolio connection verified!')">Connect with Alex</button>
</body>
</html>
        """.trimIndent()
    )

    val SAAS_LANDING = WebsiteTemplate(
        id = "saas_landing",
        title = "Next-Gen SaaS AI Landing",
        category = "SaaS",
        description = "High-converting dark neon landing page with feature cards and pricing tiers.",
        htmlContent = """
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>Pulse AI - Autonomous Workflow Cloud</title>
  <style>
    * { margin:0; padding:0; box-sizing:border-box; font-family: -apple-system, BlinkMacSystemFont, sans-serif; }
    body { background: #0B0A16; color: #FFFFFF; min-height: 100vh; padding: 24px; text-align: center; }
    .pill { display: inline-block; background: rgba(124, 77, 255, 0.2); border: 1px solid #7C4DFF; color: #D8B4FE; font-size: 12px; padding: 6px 16px; border-radius: 99px; margin-bottom: 20px; }
    h1 { font-size: 34px; font-weight: 900; line-height: 1.2; margin-bottom: 12px; }
    span.cyan { color: #00E5FF; text-shadow: 0 0 20px rgba(0,229,255,0.5); }
    p.sub { color: #9A98AF; font-size: 16px; max-width: 450px; margin: 0 auto 30px auto; line-height: 1.5; }
    .cta { background: #00E5FF; color: #090814; font-weight: 800; padding: 14px 32px; border-radius: 12px; border: none; font-size: 15px; cursor: pointer; box-shadow: 0 0 24px rgba(0,229,255,0.5); }
    .metrics { display: flex; justify-content: space-around; max-width: 450px; margin: 36px auto; border-top: 1px solid #1E1A38; border-bottom: 1px solid #1E1A38; padding: 16px 0; }
    .stat-val { font-size: 24px; font-weight: 800; color: #A855F7; }
    .stat-label { font-size: 11px; color: #7B7894; text-transform: uppercase; margin-top: 4px; }
  </style>
</head>
<body>
  <div class="pill">⚡ Automated by Flash AI Forge</div>
  <h1>Supercharge Workflows with <span class="cyan">Pulse AI</span></h1>
  <p class="sub">Deploy autonomous agents across devices with native voice intelligence and deep hardware telemetry.</p>
  <button class="cta" onclick="alert('Welcome to Pulse AI Cloud!')">Start Free 14-Day Trial</button>
  <div class="metrics">
    <div><div class="stat-val">99.98%</div><div class="stat-label">Accuracy</div></div>
    <div><div class="stat-val">120ms</div><div class="stat-label">Response</div></div>
    <div><div class="stat-val">500K+</div><div class="stat-label">Tasks Done</div></div>
  </div>
</body>
</html>
        """.trimIndent()
    )

    val GAMING_STUDIO = WebsiteTemplate(
        id = "gaming_studio",
        title = "Cyberpunk Gaming Studio",
        category = "Gaming",
        description = "Action-packed game studio page featuring glowing neon titles and launch counter.",
        htmlContent = """
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>Vortex Interactive</title>
  <style>
    * { margin:0; padding:0; box-sizing:border-box; font-family: monospace, sans-serif; }
    body { background: #07060D; color: #00E5FF; min-height: 100vh; padding: 24px; display: flex; flex-direction: column; align-items: center; justify-content: center; }
    .frame { border: 2px solid #7C4DFF; border-radius: 20px; padding: 28px; background: rgba(18, 14, 36, 0.85); box-shadow: 0 0 30px rgba(124,77,255,0.4); text-align: center; max-width: 480px; width: 100%; }
    h1 { font-size: 28px; color: #FFF; text-shadow: 0 0 10px #00E5FF; margin-bottom: 8px; }
    .subtitle { color: #A855F7; font-size: 14px; margin-bottom: 24px; }
    .countdown { font-size: 32px; font-weight: bold; color: #00E5FF; margin: 18px 0; background: #0E0A20; padding: 12px; border-radius: 12px; border: 1px dashed #00E5FF; }
    .btn-play { background: #7C4DFF; color: white; padding: 12px 24px; border-radius: 10px; border: none; font-weight: bold; font-size: 14px; cursor: pointer; }
  </style>
</head>
<body>
  <div class="frame">
    <h1>CYBER REIGN 2088</h1>
    <div class="subtitle">PROJECT STATUS: ALPHA VERIFIED</div>
    <p style="color:#C4C2D6; font-size: 13px; line-height: 1.5;">In a city ruled by rogue hyper-minds, one hacker wields the Flash neural link to reclaim humanity.</p>
    <div class="countdown" id="timer">T-MINUS 14:08:22</div>
    <button class="btn-play" onclick="alert('Access Granted! Alpha Build Unlocked.')">Pre-Order Access</button>
  </div>
</body>
</html>
        """.trimIndent()
    )

    val ALL = listOf(CYBER_PORTFOLIO, SAAS_LANDING, GAMING_STUDIO)

    fun generateCustomHtml(prompt: String): String {
        val cleanPrompt = prompt.replace("<", "").replace(">", "").trim()
        return """
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>$cleanPrompt</title>
  <style>
    * { margin:0; padding:0; box-sizing:border-box; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; }
    body { background: #0A0817; color: #FFF; min-height: 100vh; padding: 24px; display: flex; flex-direction: column; align-items: center; }
    .header { text-align: center; margin-bottom: 24px; }
    .tag { display: inline-block; background: rgba(0, 229, 255, 0.15); border: 1px solid #00E5FF; color: #00E5FF; padding: 6px 14px; border-radius: 999px; font-size: 12px; font-weight: bold; margin-bottom: 12px; }
    h1 { font-size: 30px; font-weight: 800; background: linear-gradient(135deg, #00E5FF, #A855F7); -webkit-background-clip: text; -webkit-text-fill-color: transparent; margin-bottom: 8px; }
    p.lead { color: #9E9BB5; font-size: 15px; max-width: 440px; text-align: center; line-height: 1.5; }
    .box { background: #130F28; border: 1px solid #7C4DFF; border-radius: 18px; padding: 22px; width: 100%; max-width: 480px; margin-top: 20px; box-shadow: 0 10px 30px rgba(0,0,0,0.5); }
    .feature-item { margin-bottom: 14px; display: flex; align-items: flex-start; gap: 12px; }
    .icon { font-size: 20px; }
    .feature-text { font-size: 13px; color: #CBC8E3; line-height: 1.4; }
    .cta { background: linear-gradient(90deg, #00E5FF, #7C4DFF); color: #07060E; font-weight: 800; border: none; padding: 14px 28px; border-radius: 12px; margin-top: 24px; cursor: pointer; width: 100%; max-width: 480px; font-size: 15px; }
  </style>
</head>
<body>
  <div class="header">
    <div class="tag">Flash AI Website Forge</div>
    <h1>$cleanPrompt</h1>
    <p class="lead">Crafted dynamically in real-time by Flash AI with purple & cyan Material You design architecture.</p>
  </div>

  <div class="box">
    <div class="feature-item">
      <div class="icon">⚡</div>
      <div class="feature-text"><strong>High Performance Engine:</strong> Ultra-responsive layout optimized for mobile and desktop screens.</div>
    </div>
    <div class="feature-item">
      <div class="icon">🛡️</div>
      <div class="feature-text"><strong>Zero Latency:</strong> Handcrafted modern HTML5 semantic markup with CSS3 transitions.</div>
    </div>
    <div class="feature-item">
      <div class="icon">✨</div>
      <div class="feature-text"><strong>Neon Aura:</strong> Premium dark aesthetic styled with electric purple and cyber cyan tones.</div>
    </div>
  </div>

  <button class="cta" onclick="alert('Interactivity verified on: $cleanPrompt')">Explore Now</button>
</body>
</html>
        """.trimIndent()
    }
}
