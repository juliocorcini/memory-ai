# Security Policy

Memory AI handles personal memory data, voice capture, transcripts, reminders, and optional cloud AI routing. Treat this repository as privacy-sensitive even when running in development mode.

## Reporting

Please do not open a public issue for a vulnerability or credential leak. Contact the repository owner directly through GitHub profile contact channels and include:

- A short description of the issue.
- The affected file, endpoint, or workflow.
- Reproduction steps when available.
- Whether any credential, token, user data, or signing material may be exposed.

## Publication Checklist

Before pushing or making the repository public:

- No real `.env`, `.env.local`, API keys, cloud tokens, keystores, signing configs, or service-account files are committed.
- `local.properties`, generated builds, APK/AAB artifacts, crash logs, replay logs, and model binaries are ignored.
- Example environment files contain placeholders only.
- Logs do not contain real user memory content, transcripts, phone identifiers, device serials, auth headers, or provider keys.
- Room migrations are explicit; release builds must not rely on destructive migration fallbacks.
- LLM input/output follows `docs/spec/AI-CONTRACT.md` and is validated before persistence.
- Heavy ML inference, Room work, large I/O, and network calls stay off the UI thread.

## Secrets

Use local environment variables or platform secret stores for provider credentials:

- `GEMINI_API_KEY`
- `GROQ_API_KEY`
- `CEREBRAS_API_KEY`
- `MISTRAL_API_KEY`
- `CF_API_TOKEN`
- `CF_ACCOUNT_ID`
- `OPENROUTER_API_KEY`
- `XAI_API_KEY`

Never commit real values for these keys. The repository should contain placeholders only.
