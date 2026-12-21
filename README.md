<div align="center">

<img src="docs/icon.png" width="96" height="96" alt="RikkaHub Agent" />

# RikkaHub Agent

### An AI assistant that lives on your Android device

**Not just chat: it keeps you company, remembers, learns, and operates your device.**

*Your assistant, always present.*

<p>
  <a href="https://github.com/AAAelina/rikkahub-agent/releases"><img src="https://img.shields.io/github/v/release/AAAelina/rikkahub-agent?include_prereleases&style=flat-square&label=release&color=blue" alt="Release" /></a>
  <a href="https://github.com/AAAelina/rikkahub-agent/releases"><img src="https://img.shields.io/github/downloads/AAAelina/rikkahub-agent/total?style=flat-square&color=brightgreen" alt="Downloads" /></a>
  <a href="https://github.com/AAAelina/rikkahub-agent/stargazers"><img src="https://img.shields.io/github/stars/AAAelina/rikkahub-agent?style=flat-square&color=yellow" alt="Stars" /></a>
  <img src="https://img.shields.io/badge/platform-Android%208%2B-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 8+" />
</p>

[Download APK](https://github.com/AAAelina/rikkahub-agent/releases/latest) ·
[New features](#what-this-fork-adds) ·
[Project website](https://aaaelina.github.io/rikkahub-agent/) ·
[Installation](#download-and-install) ·
[Build from source](#building-from-source)

</div>

---

## What is this

This project is based on [ExTV/RikkaHub Agent](https://github.com/ExTV/rikkahub-agent), which in turn comes from the open-source Android AI client [RikkaHub](https://github.com/rikkahub/rikkahub). It keeps the core features: multi-model chat, Android Agent tools, workflows, scheduled tasks, MCP, Skills, Telegram, Termux, SSH, and Codex OAuth.

The focus of this fork is not adding more general-purpose tools. It is anchoring an assistant to the device itself. It can appear at any time through the **system AI key, a desktop pet, and floating screenshot capture**, it has a protected Owner identity, and through **Dreaming-X** it builds a long-term understanding that you can inspect and correct.

> This is an independently maintained personal fork. Please report fork-specific issues to this repository, not to the upstream project.

---

## What this fork adds

| Feature | Purpose | Status |
| --- | --- | --- |
| **Owner Assistant** | A fixed, protected main assistant with its own Authority, Epoch, and full app control surface | Implemented |
| **System AI key chat** | Opens a floating chat from the Android system assistant entry, a hardware AI key, or a volume-key shortcut | Implemented, subject to OEM limits |
| **Desktop pet companion** | Stays on the desktop; supports short chats, motion states, TTS, diary archiving, and safe task handoff | Implemented |
| **QuickCapture** | A floating button captures the full screen or a selected region and sends it to the fixed assistant, or opens a session with a draft | Implemented |
| **Dreaming-X** | Builds three portraits (user, assistant, relationship) from an independent Experience Ledger, with evidence review, correction, and self-inspection by the assistant | Experimental |
| **Secret Vault** | Protects Provider, TTS, ASR, and MCP credentials with Android Keystore, AES-GCM, and strong biometrics | Implemented |
| **Cross-session and run control** | Reads other sessions on demand, and can add instructions, cancel, continue, or resume tasks while a generation is running | Implemented |

## Screenshots

<p align="center">
  <a href="docs/img/system-assistant-ai-key.jpg"><img src="docs/img/system-assistant-ai-key.jpg" width="31%" alt="Floating chat from the system AI key" /></a>
  <a href="docs/img/desktop-pet.jpg"><img src="docs/img/desktop-pet.jpg" width="31%" alt="Second User desktop pet settings" /></a>
  <a href="docs/img/memory-dream.jpg"><img src="docs/img/memory-dream.jpg" width="31%" alt="Memory center and Dream" /></a>
</p>

<p align="center">
  <sub>Floating chat from the AI key · Second User desktop pet · Memory center and Dream</sub>
</p>

> Screenshots come from the current development build; the UI may change in later versions. Click an image to view it at full size.

---

## Beyond the chat screen

### System AI key chat

RikkaHub Agent can register as the Android system assistant and connect the device's assistant entry points directly to the fixed Owner Assistant:

- Open a floating chat from the navigation-bar assistant gesture, a long press on the power button, or an OEM AI key.
- On restrictive systems such as MagicOS, use the double volume-key accessibility shortcut.
- Requests go to a fixed Second User session, and background tasks keep running in that session.
- The floating layer shows generation, queuing, tool execution, authorization waits, and completion.
- When a task needs to operate the screen, the floating layer steps aside so it does not block the target app.
- Emergency Stop, device lock state, and the existing safety gates still apply.

The **system AI key** here is this fork's system assistant entry point. It is not the same thing as the **Agent Keyboard** input-method tool provided by ExTV.

### Desktop pet companion

The pet is not an ordinary chat bubble on the screen. It is a restricted companion runtime bound to the Owner Assistant:

- A separate short conversation with touch feedback.
- Motion that changes with idle, thinking, tool execution, success, and failure states.
- TTS playback state and voice-driven animation.
- Short conversations can be archived as diary entries or reviewed later.
- Complex tasks are handed off to the Owner Assistant.
- The pet does not inherit Owner tool permissions, and handoffs do not bypass the original execution gates.
- Import pet packages, select globally, resize, replace, and delete.

Implementation: [pet](app/src/main/java/me/rerere/rikkahub/pet).

### Floating screenshot questions

QuickCapture hands screen content to the fixed assistant through a persistent floating button:

1. Tap the floating button to capture the current screen.
2. Choose full screen or draw a region manually.
3. Attach a preset question and send it to the current Second User session automatically.
4. With auto-send off, open the session and keep the image and question as a draft.
5. Long-press to collect several screenshots; double-tap to cancel the batch or open the menu.
6. Jump back to the current session at any time to check progress.

Preview screenshots are kept in memory only. Security diagnostics do not record screenshots, question text, or file paths. Implementation: [quickcapture](app/src/main/java/me/rerere/rikkahub/quickcapture).

---

## Owner Assistant

The Owner Assistant is the core of this fork. It is not an ordinary assistant that simply gets more tools. It is a fixed relationship, confirmed on the device and protected by identity state:

- One globally fixed Assistant and Conversation.
- Authority and Epoch bind the runtime identity, authorizations, queues, and managed execution.
- Deleting, clearing, resetting, removing the assistant, and recovery paths will not accidentally delete the fixed identity.
- Before ownership is reassigned, authorizations, queues, approvals, and executions from the old Epoch are revoked first.
- Authority, Epoch, session, and source are re-verified before every operation.
- The Owner Assistant cannot lift Emergency Stop on its own, and cannot delete or transfer its own fixed identity.

### Full app control surface

The Owner control surface contains **24 tool families and 167 actions**, covering:

- Assistants, conversations, providers, model routing, and Secret Vault
- TTS, ASR, search, web, and Telegram channels
- MCP, Skills, plugins, workflows, scheduled tasks, and alarms
- Workspace, Termux, SSH, Shizuku, and local services
- QuickCapture, the desktop pet, memory, prompts, lorebooks, and quick messages
- App settings, runtime parameters, permissions, Doctor, backup, and task cancel/recovery

A single Owner tool call can carry 1–20 actions in sequence, so combined configuration fits in a small tool schema. The full capability table and boundaries are in the [Owner control surface audit](docs/owner-complete-app-control-audit.md).

---

## Dreaming-X

Dreaming-X is an offline cognitive layer separate from normal memory. It does not replace raw chats or saved memories. Instead, it builds a stable `DreamPairScope` for the current user and current assistant, and organizes their shared experiences into a long-term portrait that can be reviewed, corrected, and rebuilt.

### Independent Experience Ledger

Dream no longer takes its scope or runtime clock from `useGlobalMemory` or the Memory Epoch. The current implementation uses the independent `dream_experiences` and `dream_experience_state` tables:

- Consecutive chat turns become experiences through the Conversation Episode Adapter.
- Confirmed memories, narrative events, insights, and theories can enter as normal sources.
- When the user explicitly corrects or rejects something, the related claim exits immediately and a high-weight experience is written.
- The ledger stores stable source references, summaries, and digests, not large blocks of chat text.
- Existing portraits stay usable when new experiences arrive, while showing Pending, Lag, and Dream Debt.

### Three portraits: user, assistant, relationship

A Dream Synthesis produces three Pair Portrait parts together:

| Portrait | Contents |
| --- | --- |
| `about_user` | The user's long-term traits, preferences, projects, plans, and constraints |
| `about_assistant` | The assistant's Learned Self Model formed from shared experience; it does not override the user-configured Identity Kernel |
| `about_relationship` | How the two interact, shared history, trust boundaries, and how the relationship changes |

Every claim carries `subjectKind`, `profileSection`, `epistemicOrigin`, `contentType`, confidence, sources, and version information. In the memory center, users can view the three portrait cards, the evidence, and the version differences, and can correct or reject wrong conclusions.

### The assistant can view its own Dream

The current assistant gets a read-only `dream_view` tool, automatically limited to its own Pair Scope:

- `summary`: the three-portrait summary, Profile Revision, and time of the latest Dream.
- `claims`: current user, assistant, and relationship claims.
- `recent`: recently absorbed experiences and portrait changes.
- `sources`: the episodes, messages, and source references for a given claim.

`dream_view` also returns Pending Experience, Dream Debt, and Lag, so the assistant knows whether unprocessed experiences remain. It cannot view other assistants' Dreams, and cannot modify, delete, or force-generate a Dream.

Dream uses its own model entry point and reuses WorkManager, leases, retries, budgets, and idle/charging/network conditions. The current Room schema is v50; the feature is still experimental. Implementation: [memory/dreaming](app/src/main/java/me/rerere/rikkahub/memory/dreaming). The read-only interface is in [DreamIntrospectionTools.kt](app/src/main/java/me/rerere/rikkahub/memory/dreaming/runtime/DreamIntrospectionTools.kt).

---

## Cross-session reading, context, and run control

### Cross-session reading

Once the user enables it, the Owner Assistant can list, read, and search other sessions. Reads run as commands, are limited to protected local sources, and are subject to device-unlock checks, call counts, and text-length limits. Results are used only for the current task and are not written to long-term memory or persisted further.

### Live run intervention

- Append steering messages while a generation is running.
- Keep a stable command identity.
- Cancel a task that is generating or running tools.
- Continue, retry, or resume failed and interrupted tasks.
- Keep a single authoritative queue across the system assistant, desktop-pet handoff, QuickCapture, Telegram, and the main chat.

### Context and OCR

- More stable context-turn selection and budget control.
- Handling of OCR attachments and large multimodal requests.
- Request-size and token-usage diagnostics.
- Compatibility fixes for import recovery, full-text search, and custom paths.

---

## Secret Vault and permission boundaries

Sensitive credentials should not be handled like ordinary chat content or settings strings:

- Provider, TTS, ASR, and MCP credentials can be stored in the local Vault.
- Encrypted with Android Keystore and AES-GCM, and excluded from backups by default.
- Viewing or editing plaintext requires BIOMETRIC_STRONG.
- Local adapters receive only short-lived, scope-limited in-memory leases.
- Plaintext is never written to Room, logs, Doctor output, backups, or normal model tool results.
- Owner, the desktop pet, and Dreaming-X each keep separate permission boundaries.
- HARDLINE, system permissions, source approval, and Emergency Stop continue to apply.

Security features are enabled on demand by default. Owner Authority only activates after it is selected and confirmed on the device.

---

## Relationship to upstream

| Project | What this project uses from it |
| --- | --- |
| [RikkaHub](https://github.com/rikkahub/rikkahub) | Android chat client, providers, multi-model and multimodal support, and the basic data structures |
| [ExTV/RikkaHub Agent](https://github.com/ExTV/rikkahub-agent) | Android Agent tools, browser, Telegram, workflows, scheduled tasks, MCP, Skills, sub-agents, Codex OAuth, and Agent Keyboard |
| **This fork** | Owner Assistant, system AI key entry, the desktop-pet companion runtime, QuickCapture, Dreaming-X, Vault, and custom run control |

Notes:

- **Codex OAuth** and ChatGPT account login come from the ExTV upstream.
- **Agent Keyboard** secure input, reading, and cursor operations come from ExTV's companion project.
- This fork's **system AI key chat** is a floating entry point for the Android system assistant. It is not the same as Agent Keyboard.
- General Memory, Skills, MCP, sub-agents, and Workflow are not unique to this fork.

<details>
<summary><strong>Inherited base features</strong></summary>

- OpenAI, Google, Anthropic, OpenRouter, Ollama, and OpenAI-compatible providers
- Codex ChatGPT OAuth, multiple accounts, and local models
- Android tools for tapping, swiping, typing, screenshots, notifications, sensors, contacts, SMS, NFC, and files
- Built-in browser, web extraction, and a browser mini-chat
- Telegram bot, Termux, SSH/SFTP, and local services
- Workflows, scheduled tasks, alarms, and external Intent triggers
- MCP, Skills, plugins, sub-agents, Doctor, and diagnostics
- Music media, TTS, ASR, backup, import, and multilingual UI

For full documentation of these features, see the corresponding upstream repositories.

</details>

---

## Feature status and limitations

| Item | Notes |
| --- | --- |
| Dreaming-X | Experimental. Pair Portraits and Experience-derived state can be rebuilt and do not replace raw chats or memories |
| System AI key | How much the system assistant, long-press power key, and AI key are exposed varies by OEM |
| MagicOS shortcut | Can use the double volume-key accessibility service; this service cannot read windows, perform gestures, or take screenshots |
| Desktop pet and QuickCapture | Require the Android overlay permission; screenshot backends may need accessibility or MediaProjection permission |
| Secret Vault | Requires a device that supports strong biometrics |
| Full database restore | Creating local backups is supported; a full cold-start database replacement path still needs manual user action |
| Release signing | Replacing the APK signature prevents installing over the existing app; back up your data before upgrading |

---

## Download and install

1. Download the latest APK from [Releases](https://github.com/AAAelina/rikkahub-agent/releases/latest).
2. Install it and add at least one LLM provider, or sign in to Codex with ChatGPT OAuth.
3. Create or select an assistant and confirm its Owner / Second User identity on the device.
4. Enable the system assistant, desktop pet, QuickCapture, or Dream as needed.
5. Grant only the Android permissions and tool categories you actually need.

### Migrating from an older Agent build

If you upgrade from a build older than `2.3.1-agent.0`, note that the application ID has changed to `excp.rikkahub`. It installs side by side with upstream RikkaHub, and Android will not treat it as an update over the old version.

Migration steps:

1. In the old app, go to Settings → Backup and create a backup.
2. Install this fork.
3. In the new app, restore the backup.
4. After confirming your data is correct, uninstall the old version.

---

## Requirements

| Item | Requirement |
| --- | --- |
| Android | 8.0+ (API 26), target API 37 |
| Architecture | arm64 or x86_64 |
| Storage | About 80 MB minimum, excluding models and cache |
| Model service | OpenAI, Google, Anthropic, OpenRouter, Codex, Ollama, or any OpenAI-compatible service |
| Optional components | Agent Keyboard, Termux, Telegram, MCP servers, local models |

---

## Building from source

Building requires a JDK, the Android SDK, and [Bun](https://bun.sh) available on your PATH. Gradle first runs the Bun build in `web-ui/`, then packages the APK.

```bash
git clone https://github.com/AAAelina/rikkahub-agent.git
cd rikkahub-agent

./gradlew test
./gradlew :app:assembleDebug
```

The default branch is `master`. Material Color Utilities ships with the `material3` module, so no extra submodule initialization is needed.

---

## Acknowledgements

| Project | Role |
| --- | --- |
| [RikkaHub](https://github.com/rikkahub/rikkahub) | Upstream Android AI client |
| [ExTV/RikkaHub Agent](https://github.com/ExTV/rikkahub-agent) | Agent capabilities and the main base of this fork |
| [Agent Keyboard](https://github.com/ExTV/agent-keyboard) | Secure input method companion, based on FlorisBoard |
| [Termux](https://github.com/termux/termux-app) | Android Linux and command execution environment |
| [whisper.cpp](https://github.com/ggerganov/whisper.cpp) | Local speech transcription |
| [JSch](https://github.com/mwiede/jsch) | SSH/SFTP client |
| [cron-utils](https://github.com/jmrozanec/cron-utils) | Cron expression parsing |

This fork is not affiliated with the official RikkaHub maintainers. Rights and contributions to the underlying client, the provider abstraction, and the original UI design belong to the upstream project and its contributors.

---

## License

The license is inherited from [RikkaHub](https://github.com/rikkahub/rikkahub). See [LICENSE](LICENSE) for details.
