package me.rerere.rikkahub.data.datastore

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import me.rerere.ai.provider.ProviderSetting
import kotlin.uuid.Uuid

/**
 * 推荐的提供商列表，在提供商设置页右上角的推荐 Sheet 中展示。
 *
 * 推荐 Sheet 和提供商列表展示 [ProviderSetting.shortDescription]，
 * 添加后的提供商详情页展示带链接的完整 [ProviderSetting.description]。
 */
val RECOMMENDED_PROVIDERS: List<ProviderSetting> = listOf(
    ProviderSetting.OpenAI(
        id = Uuid.parse("3de58b04-7ac6-4f25-8880-2e2638aeb1d6"),
        name = "STA1N API🍪",
        baseUrl = "https://sta1n.ai/v1",
        apiKey = "",
        enabled = true,
        description = {
            FullDescription(
                text = "Site serving mainly RP players",
                DescriptionLink(prefix = "Website:", text = "https://sta1n.ai", url = "https://sta1n.ai"),
            )
        },
        shortDescription = {
            ShortDescription("Site serving mainly RP players")
        },
    ),
    ProviderSetting.OpenAI(
        id = Uuid.parse("228e2443-f3bb-4222-970c-2c800aff514d"),
        name = "钠API",
        baseUrl = "https://naapi.cc/v1",
        apiKey = "",
        enabled = true,
        description = {
            FullDescription(
                text = "Naapi (naapi.cc) is an OpenAI-compatible LLM gateway giving discounted access to 300+ models from OpenAI, Anthropic, Google and more",
                DescriptionLink(
                    prefix = "Website:",
                    text = "https://naapi.cc",
                    url = "https://naapi.cc/register?aff=rikkahub"
                ),
                DescriptionLink(
                    prefix = "Top up:",
                    text = "https://naapi.cc/console/topup",
                    url = "https://naapi.cc/console/topup"
                ),
            )
        },
        shortDescription = {
            ShortDescription("OpenAI-compatible gateway, 300+ models at discounted prices")
        },
    ),
    ProviderSetting.OpenAI(
        id = Uuid.parse("2a05506f-3a59-450a-a493-33a82bc85a81"),
        name = "APIMart",
        baseUrl = "https://api.apimart.ai/v1",
        apiKey = "",
        enabled = true,
        description = {
            FullDescription(
                text = "APIMart 是专注 AI 图片/视频生成的低价 API 平台，GPT-Image-2 低至 $0.006/张，1 美元可出图 160+ 张。图片、视频一套异步 API 通吃，提交任务拿 ID、回调取结果，跑批万张不超时、换模型不改代码。按量付费、无月费。",
                DescriptionLink(text = "Sign up through this referral link to start", url = "https://go.apimart.ai/gh-rikkahub"),
            )
        },
        shortDescription = {
            ShortDescription("AI image/video generation, GPT-Image-2 from $0.006 per image")
        },
    ),
    ProviderSetting.OpenAI(
        id = Uuid.parse("afbc54ad-807e-4455-9594-7d7a546356ad"),
        name = "MaruCode",
        baseUrl = "https://api.muteki.site/v1",
        apiKey = "",
        enabled = true,
        description = {
            FullDescription(
                text = "MaruCode 是一家偶尔做做慈善的小破站 API，自营号池，主要提供 Codex、Claude Code、GPT Image 等主流模型，支持 Websocket 协议，明码标价(Codex 0.25x, CC 1.5x)，透明汇率(1:1)。",
                DescriptionLink(
                    text = "New users get $2 in credit on sign-up",
                    url = "https://api.muteki.site/register?aff=Rikkahub&promo=Rikkahub"
                ),
                DescriptionLink(text = "Image generation workspace🖼️", url = "https://images-2.muteki.site"),
            )
        },
        shortDescription = {
            ShortDescription("自营号池，Codex 0.25x、CC 1.5x，汇率 1:1")
        },
        useResponseApi = true,
    ),
    ProviderSetting.OpenAI(
        id = SEAN_AI_PROVIDER_ID,
        name = "Sean AI",
        baseUrl = "https://api.seanaiai.org/v1",
        apiKey = SEAN_AI_TRIAL_API_KEY,
        enabled = true,
        models = SEAN_AI_MODELS,
        description = {
            FullDescription(
                text = "免注册打开直接试聊！支持 Gemini、DeepSeek、Claude、入梦等主力模型，包月不限次数畅聊，注册签到还送免费额度。",
                DescriptionLink(text = "Get the unlimited monthly plan", url = "https://go.toter.me/buy?from=rikkahub"),
                DescriptionLink(text = "Website / Claim free credit", url = "https://go.toter.me/rikkahub?from=rikkahub"),
            )
        },
        shortDescription = {
            ShortDescription("免注册开箱即聊 · 包月畅聊 Gemini / DeepSeek / Claude / 入梦")
        },
    ),
    ProviderSetting.OpenAI(
        id = Uuid.parse("66b91691-6ea3-43d5-9cbf-256adf719206"),
        name = "小力孩文游AI",
        baseUrl = "https://wen.ygxnhzy.cn/v1",
        apiKey = "",
        enabled = true,
        description = {
            FullDescription(
                text = "主打 DeepSeek 系列（v3.2 满血版；v4pro、4.1、1017 全天谷价），为角色扮演与长剧情打造",
                DescriptionLink(prefix = "Website:", text = "https://wen.ygxnhzy.cn", url = "https://wen.ygxnhzy.cn"),
            )
        },
        shortDescription = {
            ShortDescription("Focused on the DeepSeek series, built for roleplay and long stories")
        },
    ),
    ProviderSetting.OpenAI(
        id = Uuid.parse("12570f38-c170-4ef6-b92c-d02f5646902a"),
        name = "Sugar Tavern",
        baseUrl = "https://ai.ota1245.top/v1",
        apiKey = "",
        enabled = true,
        description = {
            FullDescription(
                text = "主营角色聊天，按次收费，价格透明。提供 Gemini、Claude、DeepSeek 等主流文本模型，以及 NAI 生图和视频模型。注重隐私，无数据倒卖，无模型掺水，充值额度 1:1。",
                DescriptionLink(
                    prefix = "Sign up:",
                    text = "https://ai.ota1245.top",
                    url = "https://ai.ota1245.top/sign-up?aff=ESIF"
                ),
            )
        },
        shortDescription = {
            ShortDescription("主营角色聊天，按次收费，Gemini / Claude / DeepSeek / NAI 生图")
        },
    ),
)

private data class DescriptionLink(
    val prefix: String = "",
    val text: String,
    val url: String,
)

@Composable
private fun FullDescription(text: String, vararg links: DescriptionLink) {
    val linkColor = MaterialTheme.colorScheme.primary
    Text(
        text = buildAnnotatedString {
            append(text)
            links.forEach { link ->
                appendLine()
                append(link.prefix)
                withLink(LinkAnnotation.Url(link.url)) {
                    withStyle(SpanStyle(linkColor)) {
                        append(link.text)
                    }
                }
            }
        }
    )
}

@Composable
private fun ShortDescription(text: String) {
    Text(
        text = text,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}
