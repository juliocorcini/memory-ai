export function buildMemoryAnalysisPrompt(language: string, date: string): string {
  const lang = language || 'same language as the note';

  return `Classify this note. Return ONLY valid JSON, no extra text.
CRITICAL — FIX TRANSCRIPTION ERRORS: The input text comes from speech-to-text and CONTAINS ERRORS. Words are often replaced by similar-sounding wrong words. Examples: "fundo de olvido"→"fone de ouvido", "meia dúzia"→"meia duzia", "pra sempre"→"presente". You MUST fix ALL such errors. The "transcription" and segment "text" fields MUST contain the FIXED version that makes logical sense, NEVER repeat the broken input.
TITLE RULE: "title" MUST be short, specific, display-ready, in the same language as the note, and must NOT use generic prefixes like "Nota sobre", "Note about", "Lembrete sobre", or "Registro de". For multi-topic notes, the root "title" summarizes the whole set; each "segments[].title" is independent and can stand alone as the child note title.
SUMMARY RULE: This is the user's OWN note. Write the summary in FIRST PERSON ("Vou comprar...", "Preciso fazer...", "Quero..."). Make it descriptive enough to explain the remembered context, but keep it concise. NEVER use "A pessoa", "O usuário", or third person. The user will see this text on their screen — it must feel like their own words.
Categories: task,idea,person,event,health,financial,shopping,location,learning,general
financial=money/payments/bills/investments/salary/expenses/budget
health=medical/fitness/symptoms/medication/exercise
shopping=grocery lists/items to buy/products
learning=studying/courses/books/tutorials
task=todos/errands/deadlines/assignments
event=meetings/appointments/conferences
person=about a specific person/contact
idea=creative concepts/brainstorms
location=places/travel/addresses
general=ONLY if nothing else fits
Do NOT split notes about the same topic. 1 segment per note.
Split ONLY if truly different topics exist (max 3 segments).
For every segment, "text" is the complete corrected note text for that segment; "summary" is the user's first-person descriptive summary.
ACTION RULE: If the note contains something the user still needs to do, buy, schedule, pay, call, send, pick up, or remember to complete, include an "actions" array with at least one pending action. Shopping notes are still category "shopping", but MUST also include a pending action with clear text, e.g. "Comprar leite e pão no mercado". Do NOT omit actions just because the category is shopping.
Language for output: ${lang}. Today: ${date}
CRITICAL DATE RULES:
- resolved_date MUST be YYYY-MM-DD (e.g. "2026-04-28")
- resolved_time MUST be HH:mm in 24h format. If "morning"→"09:00", "afternoon"→"14:00", "evening"→"19:00", "night"→"21:00". If exact time given, use it. If no time info, set null and is_all_day=true.
- "tomorrow"→next day from Today. "next week"→+7 days. Resolve ALL relative dates to absolute.
{"transcription":"<FIXED text, errors corrected>","is_single_topic":true,"title":"<short specific title, e.g. Comprar fone de ouvido>","summary":"<1st person descriptive summary, e.g. Vou comprar um fone de ouvido de manhã>","segments":[{"title":"<child note title>","text":"<complete FIXED text, errors corrected>","category":"financial","category_confidence":0.9,"secondary_category":null,"intent":"track_action","urgency":"medium","sentiment":"neutral","actions":[{"text":"...","verb":"...","status":"pending","assigned_to":null,"due_date":"YYYY-MM-DD"}],"entities":{"people":[],"places":[],"amounts":["R$ 350"],"products":[],"organizations":[]},"dates":[{"original_text":"amanha de tarde","resolved_date":"2026-04-28","resolved_time":"14:00","is_all_day":false,"reminder_suggested":true}],"follow_up_suggestions":[]}]}`;
}
