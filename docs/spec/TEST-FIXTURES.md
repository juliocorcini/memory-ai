# Memory AI — Test Fixtures

**Version:** 1.0  
**Purpose:** Ground truth examples for testing AI pipeline accuracy.  
**Usage:** Feed each **Input** to the Gemma 4 `analyze_memory` path (with `currentDateIso=2026-04-25` and locale-aware resolution). Compare the model **arguments** JSON against **Expected**; track per-field accuracy.  
**Reference clock:** 2026-04-25 (Saturday) — use for relative date resolution in fixtures.

**Extra test keys:** `is_multi_segment` and `segment_count` appear at the root for test harnesses; they **must** satisfy `is_multi_segment === !is_single_topic` and `segment_count === segments.length`. The production `analyze_memory` schema uses `is_single_topic` only; tests may compute or assert the derived fields.

**Tolerances:** `category_confidence` may be asserted as ±0.05 if the pipeline adds calibration. `resolved_date` for vague phrases (e.g. "next week") may match within the documented disambiguation window in `AI-PIPELINE.md`.

---

## Format

Each fixture has:

- **Input:** Raw text (as if transcribed from voice or typed)  
- **Language:** `EN` or `PT` (hint for the harness; not part of the Gemma schema)  
- **Expected:** JSON object aligned with `docs/spec/AI-CONTRACT.md` (`analyze_memory`) plus `is_multi_segment` and `segment_count`  

For each segment, include: `text`, `category`, `category_confidence`, `secondary_category`, `intent`, `urgency`, `sentiment`, `actions[]`, `entities` (object), `dates[]`, `follow_up_suggestions[]`.

---

## 1. Tasks (10 examples)

### Fixture 1: Quick grocery

**Input:** `Buy milk and eggs`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "Buy milk and eggs",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Shopping: milk and eggs",
  "segments": [
    {
      "text": "Buy milk and eggs",
      "category": "shopping",
      "category_confidence": 0.92,
      "secondary_category": "task",
      "intent": "do_something",
      "urgency": "low",
      "sentiment": "neutral",
      "actions": [
        {
          "text": "Buy milk and eggs",
          "verb": "buy",
          "status": "pending",
          "assigned_to": null,
          "due_date": null
        }
      ],
      "entities": {
        "people": [],
        "places": [],
        "amounts": [],
        "products": ["milk", "eggs"],
        "organizations": []
      },
      "dates": [],
      "follow_up_suggestions": ["Add milk and eggs to the shopping list?"]
    }
  ]
}
```

### Fixture 2: Call dentist tomorrow

**Input:** `Preciso ligar pro dentista amanhã`  
**Language:** PT  

**Expected:**

```json
{
  "transcription": "Preciso ligar pro dentista amanhã",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Ligar para o dentista amanhã",
  "segments": [
    {
      "text": "Ligar para o dentista amanhã",
      "category": "task",
      "category_confidence": 0.9,
      "secondary_category": "health",
      "intent": "do_something",
      "urgency": "medium",
      "sentiment": "neutral",
      "actions": [
        {
          "text": "Ligar para o dentista",
          "verb": "call",
          "status": "pending",
          "assigned_to": null,
          "due_date": "2026-04-26"
        }
      ],
      "entities": {
        "people": [],
        "places": [],
        "amounts": [],
        "products": [],
        "organizations": []
      },
      "dates": [
        {
          "original_text": "amanhã",
          "resolved_date": "2026-04-26",
          "resolved_time": "09:00",
          "is_all_day": true,
          "reminder_suggested": true
        }
      ],
      "follow_up_suggestions": ["Lembrar de manhã no dia 26?"]
    }
  ]
}
```

### Fixture 3: Report to João by Friday

**Input:** `Send the report to João by Friday`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "Send the report to João by Friday",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Send report to João by Friday",
  "segments": [
    {
      "text": "Send the report to João by Friday",
      "category": "task",
      "category_confidence": 0.91,
      "secondary_category": null,
      "intent": "do_something",
      "urgency": "high",
      "sentiment": "neutral",
      "actions": [
        {
          "text": "Send the report to João",
          "verb": "send",
          "status": "pending",
          "assigned_to": "João",
          "due_date": "2026-05-01"
        }
      ],
      "entities": {
        "people": [{ "name": "João", "relationship": null }],
        "places": [],
        "amounts": [],
        "products": [],
        "organizations": []
      },
      "dates": [
        {
          "original_text": "Friday",
          "resolved_date": "2026-05-01",
          "resolved_time": null,
          "is_all_day": true,
          "reminder_suggested": true
        }
      ],
      "follow_up_suggestions": ["Attach the file before sending?"]
    }
  ]
}
```

### Fixture 4: Bathroom leak

**Input:** `Fix the bathroom leak`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "Fix the bathroom leak",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Fix a leak in the bathroom",
  "segments": [
    {
      "text": "Fix the bathroom leak",
      "category": "task",
      "category_confidence": 0.89,
      "secondary_category": "location",
      "intent": "do_something",
      "urgency": "medium",
      "sentiment": "neutral",
      "actions": [
        {
          "text": "Fix the bathroom leak",
          "verb": "fix",
          "status": "pending",
          "assigned_to": null,
          "due_date": null
        }
      ],
      "entities": {
        "people": [],
        "places": ["bathroom"],
        "amounts": [],
        "products": [],
        "organizations": []
      },
      "dates": [],
      "follow_up_suggestions": ["Call a plumber?", "Take a photo of the leak"] 
    }
  ]
}
```

### Fixture 5: Electric bill amount

**Input:** `Pay the electric bill, it's R$180`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "Pay the electric bill, it's R$180",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Pay R$180 electric bill",
  "segments": [
    {
      "text": "Pay the electric bill, R$180",
      "category": "financial",
      "category_confidence": 0.93,
      "secondary_category": "task",
      "intent": "do_something",
      "urgency": "medium",
      "sentiment": "neutral",
      "actions": [
        {
          "text": "Pay the electric bill",
          "verb": "pay",
          "status": "pending",
          "assigned_to": null,
          "due_date": null
        }
      ],
      "entities": {
        "people": [],
        "places": [],
        "amounts": [{ "value": "180", "currency": "BRL" }],
        "products": [],
        "organizations": []
      },
      "dates": [],
      "follow_up_suggestions": ["Set due date from the bar code?"]
    }
  ]
}
```

### Fixture 6: Gift for Ana / Natura

**Input:** `Comprar presente pra Ana, ela gosta de perfume da Natura`  
**Language:** PT  

**Expected:**

```json
{
  "transcription": "Comprar presente pra Ana, ela gosta de perfume da Natura",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Comprar presente para Ana; prefere perfume Natura",
  "segments": [
    {
      "text": "Comprar presente para Ana; gosta de perfume Natura",
      "category": "shopping",
      "category_confidence": 0.9,
      "secondary_category": "person",
      "intent": "do_something",
      "urgency": "low",
      "sentiment": "positive",
      "actions": [
        {
          "text": "Comprar presente para Ana",
          "verb": "buy",
          "status": "pending",
          "assigned_to": null,
          "due_date": null
        }
      ],
      "entities": {
        "people": [{ "name": "Ana", "relationship": null }],
        "places": [],
        "amounts": [],
        "products": ["perfume Natura"],
        "organizations": ["Natura"]
      },
      "dates": [],
      "follow_up_suggestions": ["Lembrar do aniversário dela?"]
    }
  ]
}
```

### Fixture 7: Printer toner

**Input:** `Order new toner for the printer`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "Order new toner for the printer",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Order toner for the printer",
  "segments": [
    {
      "text": "Order new toner for the printer",
      "category": "shopping",
      "category_confidence": 0.91,
      "secondary_category": "task",
      "intent": "do_something",
      "urgency": "low",
      "sentiment": "neutral",
      "actions": [
        {
          "text": "Order new toner for the printer",
          "verb": "order",
          "status": "pending",
          "assigned_to": null,
          "due_date": null
        }
      ],
      "entities": {
        "people": [],
        "places": [],
        "amounts": [],
        "products": ["toner"],
        "organizations": []
      },
      "dates": [],
      "follow_up_suggestions": ["Check printer model number first"]
    }
  ]
}
```

### Fixture 8: Passport before July

**Input:** `Need to renew my passport before July`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "Need to renew my passport before July",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Renew passport before July",
  "segments": [
    {
      "text": "Renew passport before July",
      "category": "task",
      "category_confidence": 0.88,
      "secondary_category": "general",
      "intent": "do_something",
      "urgency": "medium",
      "sentiment": "neutral",
      "actions": [
        {
          "text": "Renew passport",
          "verb": "renew",
          "status": "pending",
          "assigned_to": null,
          "due_date": "2026-06-30"
        }
      ],
      "entities": {
        "people": [],
        "places": [],
        "amounts": [],
        "products": [],
        "organizations": []
      },
      "dates": [
        {
          "original_text": "before July",
          "resolved_date": "2026-06-30",
          "resolved_time": null,
          "is_all_day": true,
          "reminder_suggested": true
        }
      ],
      "follow_up_suggestions": ["Check passport agency appointment slots"] 
    }
  ]
}
```

### Fixture 9: Wash car this weekend

**Input:** `Lavar o carro neste fim de semana`  
**Language:** PT  

**Expected:**

```json
{
  "transcription": "Lavar o carro neste fim de semana",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Lavar o carro neste fim de semana",
  "segments": [
    {
      "text": "Lavar o carro neste fim de semana",
      "category": "task",
      "category_confidence": 0.87,
      "secondary_category": null,
      "intent": "do_something",
      "urgency": "low",
      "sentiment": "neutral",
      "actions": [
        {
          "text": "Lavar o carro",
          "verb": "wash",
          "status": "pending",
          "assigned_to": null,
          "due_date": "2026-04-26"
        }
      ],
      "entities": {
        "people": [],
        "places": [],
        "amounts": [],
        "products": [],
        "organizations": []
      },
      "dates": [
        {
          "original_text": "neste fim de semana",
          "resolved_date": "2026-04-26",
          "resolved_time": null,
          "is_all_day": true,
          "reminder_suggested": true
        }
      ],
      "follow_up_suggestions": ["Lembrar sábado de manhã?"]
    }
  ]
}
```

### Fixture 10: Book Italian restaurant

**Input:** `Book a table at the Italian restaurant for Saturday 8pm`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "Book a table at the Italian restaurant for Saturday 8pm",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Book Italian restaurant table Saturday 8pm",
  "segments": [
    {
      "text": "Book a table at the Italian restaurant for Saturday 8pm",
      "category": "task",
      "category_confidence": 0.9,
      "secondary_category": "event",
      "intent": "do_something",
      "urgency": "medium",
      "sentiment": "positive",
      "actions": [
        {
          "text": "Book a table at the Italian restaurant",
          "verb": "book",
          "status": "pending",
          "assigned_to": null,
          "due_date": "2026-04-25"
        }
      ],
      "entities": {
        "people": [],
        "places": ["Italian restaurant"],
        "amounts": [],
        "products": [],
        "organizations": []
      },
      "dates": [
        {
          "original_text": "Saturday 8pm",
          "resolved_date": "2026-04-25",
          "resolved_time": "20:00",
          "is_all_day": false,
          "reminder_suggested": true
        }
      ],
      "follow_up_suggestions": ["Confirm number of guests"] 
    }
  ]
}
```

---

## 2. Multi-topic (stream splitting) (10 examples)

### Fixture 11: Four topics (milk, dentist, sister birthday, inspection)

**Input:** `OK so I need to buy milk... Oh and call the dentist tomorrow... My sister's birthday is next week, she likes perfume from Natura... And remind me about the car inspection in July.`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "OK so I need to buy milk... Oh and call the dentist tomorrow... My sister's birthday is next week, she likes perfume from Natura... And remind me about the car inspection in July.",
  "is_single_topic": false,
  "is_multi_segment": true,
  "segment_count": 4,
  "summary": "Milk, dentist, sister birthday gift, car inspection in July",
  "segments": [
    {
      "text": "Buy milk",
      "category": "shopping",
      "category_confidence": 0.9,
      "secondary_category": null,
      "intent": "do_something",
      "urgency": "low",
      "sentiment": "neutral",
      "actions": [
        { "text": "Buy milk", "verb": "buy", "status": "pending", "assigned_to": null, "due_date": null }
      ],
      "entities": { "people": [], "places": [], "amounts": [], "products": ["milk"], "organizations": [] },
      "dates": [],
      "follow_up_suggestions": ["Add to shopping list?"] 
    },
    {
      "text": "Call the dentist tomorrow",
      "category": "task",
      "category_confidence": 0.9,
      "secondary_category": "health",
      "intent": "do_something",
      "urgency": "high",
      "sentiment": "neutral",
      "actions": [
        { "text": "Call the dentist", "verb": "call", "status": "pending", "assigned_to": null, "due_date": "2026-04-26" }
      ],
      "entities": { "people": [], "places": [], "amounts": [], "products": [], "organizations": [] },
      "dates": [
        { "original_text": "tomorrow", "resolved_date": "2026-04-26", "resolved_time": "09:00", "is_all_day": true, "reminder_suggested": true }
      ],
      "follow_up_suggestions": ["Call first thing?"] 
    },
    {
      "text": "Sister's birthday is next week; she likes Natura perfume",
      "category": "person",
      "category_confidence": 0.86,
      "secondary_category": "event",
      "intent": "remember_info",
      "urgency": "medium",
      "sentiment": "positive",
      "actions": [
        { "text": "Get birthday gift for sister", "verb": "buy", "status": "pending", "assigned_to": null, "due_date": "2026-05-02" }
      ],
      "entities": {
        "people": [{ "name": "sister", "relationship": "sister" }],
        "places": [],
        "amounts": [],
        "products": ["Natura perfume"],
        "organizations": ["Natura"]
      },
      "dates": [
        { "original_text": "next week", "resolved_date": "2026-05-02", "resolved_time": null, "is_all_day": true, "reminder_suggested": true }
      ],
      "follow_up_suggestions": ["Set gift budget?"] 
    },
    {
      "text": "Car inspection in July",
      "category": "task",
      "category_confidence": 0.88,
      "secondary_category": "general",
      "intent": "do_something",
      "urgency": "low",
      "sentiment": "neutral",
      "actions": [
        { "text": "Car inspection", "verb": "schedule", "status": "pending", "assigned_to": null, "due_date": "2026-07-15" }
      ],
      "entities": { "people": [], "places": [], "amounts": [], "products": [], "organizations": [] },
      "dates": [
        { "original_text": "in July", "resolved_date": "2026-07-15", "resolved_time": null, "is_all_day": true, "reminder_suggested": true }
      ],
      "follow_up_suggestions": ["Check DMV appointment rules"] 
    }
  ]
}
```

### Fixture 12: João meeting, medicine, app idea (3 segments)

**Input:** `Reunião com João sexta às 15h. Ah e preciso comprar remédio pra dor de cabeça. Tive uma ideia de app de rastreamento de pets.`  
**Language:** PT  

**Expected:**

```json
{
  "transcription": "Reunião com João sexta às 15h. Ah e preciso comprar remédio pra dor de cabeça. Tive uma ideia de app de rastreamento de pets.",
  "is_single_topic": false,
  "is_multi_segment": true,
  "segment_count": 3,
  "summary": "Reunião com João, compra de remédio, ideia de app de pets",
  "segments": [
    {
      "text": "Reunião com João sexta às 15h",
      "category": "event",
      "category_confidence": 0.9,
      "secondary_category": "task",
      "intent": "do_something",
      "urgency": "medium",
      "sentiment": "neutral",
      "actions": [
        { "text": "Reunião com João", "verb": "attend", "status": "pending", "assigned_to": null, "due_date": "2026-05-01" }
      ],
      "entities": { "people": [{ "name": "João", "relationship": null }], "places": [], "amounts": [], "products": [], "organizations": [] },
      "dates": [
        { "original_text": "sexta às 15h", "resolved_date": "2026-05-01", "resolved_time": "15:00", "is_all_day": false, "reminder_suggested": true }
      ],
      "follow_up_suggestions": ["Enviar pauta antes?"] 
    },
    {
      "text": "Comprar remédio para dor de cabeça",
      "category": "shopping",
      "category_confidence": 0.88,
      "secondary_category": "health",
      "intent": "do_something",
      "urgency": "medium",
      "sentiment": "neutral",
      "actions": [
        { "text": "Comprar remédio para dor de cabeça", "verb": "buy", "status": "pending", "assigned_to": null, "due_date": null }
      ],
      "entities": { "people": [], "places": ["farmácia"], "amounts": [], "products": ["remédio"], "organizations": [] },
      "dates": [],
      "follow_up_suggestions": ["Anotar nome do remédio que funciona?"] 
    },
    {
      "text": "Ideia de app de rastreamento de pets",
      "category": "idea",
      "category_confidence": 0.87,
      "secondary_category": "learning",
      "intent": "creative",
      "urgency": "low",
      "sentiment": "excited",
      "actions": [],
      "entities": { "people": [], "places": [], "amounts": [], "products": [], "organizations": [] },
      "dates": [],
      "follow_up_suggestions": ["Criar um quadro de features?", "Pesquisar concorrentes"] 
    }
  ]
}
```

### Fixture 13: Work + home (2 segments)

**Input:** `Ship the v2 build to staging before lunch. After work pick up the kids at school at four.`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "Ship the v2 build to staging before lunch. After work pick up the kids at school at four.",
  "is_single_topic": false,
  "is_multi_segment": true,
  "segment_count": 2,
  "summary": "Deploy to staging; pick up kids at school at 4",
  "segments": [
    {
      "text": "Ship the v2 build to staging before lunch",
      "category": "task",
      "category_confidence": 0.9,
      "secondary_category": null,
      "intent": "do_something",
      "urgency": "high",
      "sentiment": "neutral",
      "actions": [
        { "text": "Ship v2 build to staging", "verb": "ship", "status": "pending", "assigned_to": null, "due_date": "2026-04-25" }
      ],
      "entities": { "people": [], "places": ["staging"], "amounts": [], "products": [], "organizations": [] },
      "dates": [
        { "original_text": "before lunch", "resolved_date": "2026-04-25", "resolved_time": "12:00", "is_all_day": false, "reminder_suggested": true }
      ],
      "follow_up_suggestions": ["Run CI green first?"] 
    },
    {
      "text": "Pick up the kids at school at four",
      "category": "task",
      "category_confidence": 0.89,
      "secondary_category": "person",
      "intent": "do_something",
      "urgency": "high",
      "sentiment": "positive",
      "actions": [
        { "text": "Pick up kids at school", "verb": "pick_up", "status": "pending", "assigned_to": null, "due_date": "2026-04-25" }
      ],
      "entities": { "people": [], "places": ["school"], "amounts": [], "products": [], "organizations": [] },
      "dates": [
        { "original_text": "at four", "resolved_date": "2026-04-25", "resolved_time": "16:00", "is_all_day": false, "reminder_suggested": true }
      ],
      "follow_up_suggestions": ["Set alarm 15 min before?"] 
    }
  ]
}
```

### Fixture 14: PT mixed errand and reflection (2 segments)

**Input:** `Hoje vou passar no banco e sacar duzentos. Às vezes acho que tô indo devagar demais com o projeto pessoal.`  
**Language:** PT  

**Expected:**

```json
{
  "transcription": "Hoje vou passar no banco e sacar duzentos. Às vezes acho que tô indo devagar demais com o projeto pessoal.",
  "is_single_topic": false,
  "is_multi_segment": true,
  "segment_count": 2,
  "summary": "Ir ao banco sacar R$200; pensamento sobre ritmo do projeto pessoal",
  "segments": [
    {
      "text": "Passar no banco e sacar R$200",
      "category": "financial",
      "category_confidence": 0.9,
      "secondary_category": "task",
      "intent": "do_something",
      "urgency": "medium",
      "sentiment": "neutral",
      "actions": [
        { "text": "Passar no banco e sacar R$200", "verb": "withdraw", "status": "pending", "assigned_to": null, "due_date": "2026-04-25" }
      ],
      "entities": { "people": [], "places": ["banco"], "amounts": [{ "value": "200", "currency": "BRL" }], "products": [], "organizations": [] },
      "dates": [
        { "original_text": "Hoje", "resolved_date": "2026-04-25", "resolved_time": null, "is_all_day": true, "reminder_suggested": true }
      ],
      "follow_up_suggestions": ["Verificar limite de saque?"] 
    },
    {
      "text": "Preocupação: ir devagar com o projeto pessoal",
      "category": "health",
      "category_confidence": 0.82,
      "secondary_category": "idea",
      "intent": "emotional",
      "urgency": "none",
      "sentiment": "negative",
      "actions": [],
      "entities": { "people": [], "places": [], "amounts": [], "products": [], "organizations": [] },
      "dates": [],
      "follow_up_suggestions": ["Quebrar o projeto em micro-passos?"] 
    }
  ]
}
```

### Fixture 15: Three quick errands

**Input:** `Email Maria about the contract, water the plants, and remember the Wi-Fi password is bluefish22 but only on the guest network.`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "Email Maria about the contract, water the plants, and remember the Wi-Fi password is bluefish22 but only on the guest network.",
  "is_single_topic": false,
  "is_multi_segment": true,
  "segment_count": 3,
  "summary": "Email to Maria, water plants, save guest Wi-Fi password",
  "segments": [
    {
      "text": "Email Maria about the contract",
      "category": "task",
      "category_confidence": 0.9,
      "secondary_category": null,
      "intent": "do_something",
      "urgency": "medium",
      "sentiment": "neutral",
      "actions": [
        { "text": "Email Maria about the contract", "verb": "email", "status": "pending", "assigned_to": null, "due_date": null }
      ],
      "entities": { "people": [{ "name": "Maria", "relationship": null }], "places": [], "amounts": [], "products": [], "organizations": [] },
      "dates": [],
      "follow_up_suggestions": ["Attach the PDF?"] 
    },
    {
      "text": "Water the plants",
      "category": "task",
      "category_confidence": 0.88,
      "secondary_category": null,
      "intent": "do_something",
      "urgency": "low",
      "sentiment": "neutral",
      "actions": [
        { "text": "Water the plants", "verb": "water", "status": "pending", "assigned_to": null, "due_date": null }
      ],
      "entities": { "people": [], "places": [], "amounts": [], "products": [], "organizations": [] },
      "dates": [],
      "follow_up_suggestions": ["Set every other day reminder?"] 
    },
    {
      "text": "Wi-Fi guest password: bluefish22",
      "category": "general",
      "category_confidence": 0.85,
      "secondary_category": "location",
      "intent": "remember_info",
      "urgency": "none",
      "sentiment": "neutral",
      "actions": [],
      "entities": { "people": [], "places": ["guest network"], "amounts": [], "products": [], "organizations": [] },
      "dates": [],
      "follow_up_suggestions": ["Store in secure note only"] 
    }
  ]
}
```

### Fixture 16: Four-topic rapid list

**Input:** `Charge the e-bike, cancel the free trial of that design tool, my mom arrives Tuesday morning, and I should stretch my calves every day for two weeks per the physio.`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "Charge the e-bike, cancel the free trial of that design tool, my mom arrives Tuesday morning, and I should stretch my calves every day for two weeks per the physio.",
  "is_single_topic": false,
  "is_multi_segment": true,
  "segment_count": 4,
  "summary": "E-bike, cancel trial, mom visit, stretch routine",
  "segments": [
    {
      "text": "Charge the e-bike",
      "category": "task",
      "category_confidence": 0.88,
      "secondary_category": "shopping",
      "intent": "do_something",
      "urgency": "low",
      "sentiment": "neutral",
      "actions": [
        { "text": "Charge the e-bike", "verb": "charge", "status": "pending", "assigned_to": null, "due_date": null }
      ],
      "entities": { "people": [], "places": [], "amounts": [], "products": ["e-bike"], "organizations": [] },
      "dates": [],
      "follow_up_suggestions": [] 
    },
    {
      "text": "Cancel the free trial of the design tool",
      "category": "task",
      "category_confidence": 0.86,
      "secondary_category": "financial",
      "intent": "do_something",
      "urgency": "medium",
      "sentiment": "neutral",
      "actions": [
        { "text": "Cancel design tool free trial", "verb": "cancel", "status": "pending", "assigned_to": null, "due_date": null }
      ],
      "entities": { "people": [], "places": [], "amounts": [], "products": [], "organizations": [] },
      "dates": [],
      "follow_up_suggestions": ["Check billing date first"] 
    },
    {
      "text": "Mom arrives Tuesday morning",
      "category": "event",
      "category_confidence": 0.9,
      "secondary_category": "person",
      "intent": "remember_info",
      "urgency": "medium",
      "sentiment": "positive",
      "actions": [
        { "text": "Prepare for mom's arrival", "verb": "prepare", "status": "pending", "assigned_to": null, "due_date": "2026-04-28" }
      ],
      "entities": { "people": [{ "name": "mom", "relationship": "mother" }], "places": [], "amounts": [], "products": [], "organizations": [] },
      "dates": [
        { "original_text": "Tuesday morning", "resolved_date": "2026-04-28", "resolved_time": "10:00", "is_all_day": false, "reminder_suggested": true }
      ],
      "follow_up_suggestions": ["Check flight?"] 
    },
    {
      "text": "Stretch calves daily for two weeks (physio)",
      "category": "health",
      "category_confidence": 0.88,
      "secondary_category": "task",
      "intent": "track_status",
      "urgency": "medium",
      "sentiment": "neutral",
      "actions": [
        { "text": "Daily calf stretches for two weeks", "verb": "stretch", "status": "pending", "assigned_to": null, "due_date": "2026-05-09" }
      ],
      "entities": { "people": [], "places": [], "amounts": [], "products": [], "organizations": [] },
      "dates": [
        { "original_text": "every day for two weeks", "resolved_date": "2026-04-25", "resolved_time": "08:00", "is_all_day": false, "reminder_suggested": true }
      ],
      "follow_up_suggestions": ["Habit stack after brushing teeth?"] 
    }
  ]
}
```

### Fixture 17: Interleaved work and life (2 segments)

**Input:** `Pausa. Lembra: deadline do relatório é segunda. E fala pro Pedro que a festa dele vai ser no sábado que vem no mesmo bar de sempre.`  
**Language:** PT  

**Expected:**

```json
{
  "transcription": "Pausa. Lembra: deadline do relatório é segunda. E fala pro Pedro que a festa dele vai ser no sábado que vem no mesmo bar de sempre.",
  "is_single_topic": false,
  "is_multi_segment": true,
  "segment_count": 2,
  "summary": "Deadline relatório segunda; avisar Pedro sobre festa no sábado",
  "segments": [
    {
      "text": "Deadline do relatório é segunda",
      "category": "task",
      "category_confidence": 0.9,
      "secondary_category": "financial",
      "intent": "do_something",
      "urgency": "high",
      "sentiment": "neutral",
      "actions": [
        { "text": "Entregar relatório", "verb": "submit", "status": "pending", "assigned_to": null, "due_date": "2026-04-28" }
      ],
      "entities": { "people": [], "places": [], "amounts": [], "products": [], "organizations": [] },
      "dates": [
        { "original_text": "segunda", "resolved_date": "2026-04-28", "resolved_time": "17:00", "is_all_day": false, "reminder_suggested": true }
      ],
      "follow_up_suggestions": ["Bloquear tempo na sexta para revisar?"] 
    },
    {
      "text": "Avisar Pedro: festa no sábado que vem no mesmo bar",
      "category": "event",
      "category_confidence": 0.88,
      "secondary_category": "person",
      "intent": "delegate",
      "urgency": "low",
      "sentiment": "positive",
      "actions": [
        { "text": "Falar com Pedro sobre a festa", "verb": "tell", "status": "pending", "assigned_to": null, "due_date": null }
      ],
      "entities": { "people": [{ "name": "Pedro", "relationship": null }], "places": ["bar"], "amounts": [], "products": [], "organizations": [] },
      "dates": [
        { "original_text": "sábado que vem", "resolved_date": "2026-05-02", "resolved_time": null, "is_all_day": true, "reminder_suggested": true }
      ],
      "follow_up_suggestions": ["Confirmar reserva do bar?"] 
    }
  ]
}
```

### Fixture 18: Tri-language flavor (2 segments)

**Input:** `Buy croissants at the boulangerie. Depois liguei pro Uber mas cancelaram, vou de metrô mesmo.`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "Buy croissants at the boulangerie. Depois liguei pro Uber mas cancelaram, vou de metrô mesmo.",
  "is_single_topic": false,
  "is_multi_segment": true,
  "segment_count": 2,
  "summary": "Buy croissants; Uber cancelled, take metro instead",
  "segments": [
    {
      "text": "Buy croissants at the boulangerie",
      "category": "shopping",
      "category_confidence": 0.9,
      "secondary_category": "task",
      "intent": "do_something",
      "urgency": "low",
      "sentiment": "positive",
      "actions": [
        { "text": "Buy croissants at the boulangerie", "verb": "buy", "status": "pending", "assigned_to": null, "due_date": null }
      ],
      "entities": { "people": [], "places": ["boulangerie"], "amounts": [], "products": ["croissants"], "organizations": [] },
      "dates": [],
      "follow_up_suggestions": [] 
    },
    {
      "text": "Uber cancelled; will take the metro",
      "category": "task",
      "category_confidence": 0.85,
      "secondary_category": "location",
      "intent": "decide",
      "urgency": "medium",
      "sentiment": "neutral",
      "actions": [
        { "text": "Take the metro", "verb": "take", "status": "pending", "assigned_to": null, "due_date": null }
      ],
      "entities": { "people": [], "places": ["metro"], "amounts": [], "products": [], "organizations": ["Uber"] },
      "dates": [],
      "follow_up_suggestions": ["Check metro line and last train"] 
    }
  ]
}
```

### Fixture 19: Meeting notes burst (3 segments)

**Input:** `Client wants darker blue in the header only. We owe them a revised Figma by Wednesday EOD. Also unrelated: I need new running shoes, mine are worn through at the heel.`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "Client wants darker blue in the header only. We owe them a revised Figma by Wednesday EOD. Also unrelated: I need new running shoes, mine are worn through at the heel.",
  "is_single_topic": false,
  "is_multi_segment": true,
  "segment_count": 3,
  "summary": "Design feedback; Figma by Wed EOD; buy running shoes",
  "segments": [
    {
      "text": "Client wants darker blue in the header only",
      "category": "idea",
      "category_confidence": 0.86,
      "secondary_category": "task",
      "intent": "remember_info",
      "urgency": "medium",
      "sentiment": "neutral",
      "actions": [],
      "entities": { "people": [], "places": [], "amounts": [], "products": ["Figma", "header"], "organizations": [] },
      "dates": [],
      "follow_up_suggestions": ["Log as client decision"] 
    },
    {
      "text": "Revised Figma by Wednesday EOD",
      "category": "task",
      "category_confidence": 0.9,
      "secondary_category": null,
      "intent": "do_something",
      "urgency": "high",
      "sentiment": "neutral",
      "actions": [
        { "text": "Send revised Figma to client", "verb": "send", "status": "pending", "assigned_to": null, "due_date": "2026-04-30" }
      ],
      "entities": { "people": [], "places": [], "amounts": [], "products": ["Figma"], "organizations": [] },
      "dates": [
        { "original_text": "Wednesday EOD", "resolved_date": "2026-04-30", "resolved_time": "18:00", "is_all_day": false, "reminder_suggested": true }
      ],
      "follow_up_suggestions": ["Sync with design lead?"] 
    },
    {
      "text": "Need new running shoes, worn at heel",
      "category": "shopping",
      "category_confidence": 0.88,
      "secondary_category": "health",
      "intent": "do_something",
      "urgency": "low",
      "sentiment": "negative",
      "actions": [
        { "text": "Buy new running shoes", "verb": "buy", "status": "pending", "assigned_to": null, "due_date": null }
      ],
      "entities": { "people": [], "places": [], "amounts": [], "products": ["running shoes"], "organizations": [] },
      "dates": [],
      "follow_up_suggestions": ["Gait analysis at a running store?"] 
    }
  ]
}
```

### Fixture 20: Finances and pet (2 segments)

**Input:** `Transferi trezentos reais pro aluguel. Ah, e a Raquel disse que a vacina da cachorra é mês que vem.`  
**Language:** PT  

**Expected:**

```json
{
  "transcription": "Transferi trezentos reais pro aluguel. Ah, e a Raquel disse que a vacina da cachorra é mês que vem.",
  "is_single_topic": false,
  "is_multi_segment": true,
  "segment_count": 2,
  "summary": "Transferência de R$300 para aluguel; vacina da cachorra mês que vem (Raquel)",
  "segments": [
    {
      "text": "Transferir R$300 para o aluguel (feito ou planejado)",
      "category": "financial",
      "category_confidence": 0.9,
      "secondary_category": "task",
      "intent": "track_status",
      "urgency": "high",
      "sentiment": "neutral",
      "actions": [
        { "text": "Transferir aluguel R$300", "verb": "transfer", "status": "done", "assigned_to": null, "due_date": "2026-04-25" }
      ],
      "entities": { "people": [], "places": [], "amounts": [{ "value": "300", "currency": "BRL" }], "products": [], "organizations": [] },
      "dates": [
        { "original_text": "hoje (implícito)", "resolved_date": "2026-04-25", "resolved_time": null, "is_all_day": true, "reminder_suggested": false }
      ],
      "follow_up_suggestions": ["Guardar comprovante?"] 
    },
    {
      "text": "Raquel: vacina da cachorra mês que vem",
      "category": "health",
      "category_confidence": 0.86,
      "secondary_category": "event",
      "intent": "remember_info",
      "urgency": "medium",
      "sentiment": "neutral",
      "actions": [
        { "text": "Agendar vacina da cachorra", "verb": "schedule", "status": "pending", "assigned_to": null, "due_date": "2026-05-25" }
      ],
      "entities": { "people": [{ "name": "Raquel", "relationship": null }], "places": ["vet"], "amounts": [], "products": [], "organizations": [] },
      "dates": [
        { "original_text": "mês que vem", "resolved_date": "2026-05-25", "resolved_time": null, "is_all_day": true, "reminder_suggested": true }
      ],
      "follow_up_suggestions": ["Ligar na clínica da Raquel?"] 
    }
  ]
}
```

---

## 3. People & Entities (10 examples)

### Fixture 21: Doctor and address

**Input:** `Dr. Helena Souza at Clínica Vida in Pinheiros said I should get a vitamin D test before starting the new supplement.`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "Dr. Helena Souza at Clínica Vida in Pinheiros said I should get a vitamin D test before starting the new supplement.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Helena Souza, Clínica Vida Pinheiros: vitamina D test before new supplement",
  "segments": [
    {
      "text": "Dr. Helena Souza, Clínica Vida, Pinheiros: get vitamin D test before new supplement",
      "category": "health",
      "category_confidence": 0.9,
      "secondary_category": "task",
      "intent": "do_something",
      "urgency": "medium",
      "sentiment": "neutral",
      "actions": [
        { "text": "Get vitamin D blood test", "verb": "schedule", "status": "pending", "assigned_to": null, "due_date": null }
      ],
      "entities": {
        "people": [{ "name": "Helena Souza", "relationship": "healthcare_provider" }],
        "places": ["Pinheiros", "Clínica Vida"],
        "amounts": [],
        "products": ["supplement", "vitamin D test"],
        "organizations": ["Clínica Vida"]
      },
      "dates": [],
      "follow_up_suggestions": ["Ask which lab the clinic prefers"] 
    }
  ]
}
```

### Fixture 22: Company and person

**Input:** `Conversei com a recruiters da Stone sobre a vaga sênior; a Patricia vai retornar na terça com feedback.`  
**Language:** PT  

**Expected:**

```json
{
  "transcription": "Conversei com a recruiters da Stone sobre a vaga sênior; a Patricia vai retornar na terça com feedback.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Stone, vaga sênior; Patricia retorna terça com feedback",
  "segments": [
    {
      "text": "Stone recruiter; Patricia com feedback na terça",
      "category": "task",
      "category_confidence": 0.88,
      "secondary_category": "person",
      "intent": "track_status",
      "urgency": "medium",
      "sentiment": "positive",
      "actions": [
        { "text": "Aguardar retorno de Patricia (Stone)", "verb": "wait", "status": "waiting", "assigned_to": null, "due_date": "2026-04-29" }
      ],
      "entities": {
        "people": [{ "name": "Patricia", "relationship": null }],
        "places": [],
        "amounts": [],
        "products": [],
        "organizations": ["Stone"]
      },
      "dates": [
        { "original_text": "terça", "resolved_date": "2026-04-29", "resolved_time": null, "is_all_day": true, "reminder_suggested": true }
      ],
      "follow_up_suggestions": ["Anotar perguntas para follow-up?"] 
    }
  ]
}
```

### Fixture 23: Multi-person dinner

**Input:** `Dinner with Alex, Ben, and Chiara at 7:30 at Osteria del Mare, reservation under my name.`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "Dinner with Alex, Ben, and Chiara at 7:30 at Osteria del Mare, reservation under my name.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Dinner Osteria del Mare 7:30 with Alex, Ben, Chiara",
  "segments": [
    {
      "text": "Dinner with Alex, Ben, Chiara at Osteria del Mare 7:30, reservation in my name",
      "category": "event",
      "category_confidence": 0.91,
      "secondary_category": "location",
      "intent": "remember_info",
      "urgency": "medium",
      "sentiment": "positive",
      "actions": [
        { "text": "Dinner at Osteria del Mare", "verb": "attend", "status": "pending", "assigned_to": null, "due_date": null }
      ],
      "entities": {
        "people": [
          { "name": "Alex", "relationship": null },
          { "name": "Ben", "relationship": null },
          { "name": "Chiara", "relationship": null }
        ],
        "places": ["Osteria del Mare"],
        "amounts": [],
        "products": [],
        "organizations": []
      },
      "dates": [
        { "original_text": "7:30", "resolved_date": "2026-04-25", "resolved_time": "19:30", "is_all_day": false, "reminder_suggested": true }
      ],
      "follow_up_suggestions": ["Confirm headcount?"] 
    }
  ]
}
```

### Fixture 24: NGO donation

**Input:** `Doar cinquenta reais mensais para a Amigos do Bem via PIX, chave no site deles, começando mês que vem.`  
**Language:** PT  

**Expected:**

```json
{
  "transcription": "Doar cinquenta reais mensais para a Amigos do Bem via PIX, chave no site deles, começando mês que vem.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Doação R$50/mês Amigos do Bem via PIX, início mês que vem",
  "segments": [
    {
      "text": "Doação mensal R$50 Amigos do Bem via PIX, início mês que vem",
      "category": "financial",
      "category_confidence": 0.9,
      "secondary_category": "task",
      "intent": "do_something",
      "urgency": "low",
      "sentiment": "positive",
      "actions": [
        { "text": "Set up monthly R$50 PIX donation to Amigos do Bem", "verb": "donate", "status": "pending", "assigned_to": null, "due_date": "2026-05-25" }
      ],
      "entities": {
        "people": [],
        "places": [],
        "amounts": [{ "value": "50", "currency": "BRL" }],
        "products": [],
        "organizations": ["Amigos do Bem"]
      },
      "dates": [
        { "original_text": "mês que vem (início)", "resolved_date": "2026-05-25", "resolved_time": null, "is_all_day": true, "reminder_suggested": true }
      ],
      "follow_up_suggestions": ["Save receipt for taxes?"] 
    }
  ]
}
```

### Fixture 25: School pickup road

**Input:** `Pick up Lucas from Escola Santi at Rua Peixoto 120; traffic is bad on Corifeu after four.`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "Pick up Lucas from Escola Santi at Rua Peixoto 120; traffic is bad on Corifeu after four.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Pick up Lucas, Escola Santi, Rua Peixoto 120; Corifeu traffic after 4",
  "segments": [
    {
      "text": "Pick up Lucas at Escola Santi, Rua Peixoto 120; avoid Corifeu after 4pm",
      "category": "task",
      "category_confidence": 0.89,
      "secondary_category": "location",
      "intent": "do_something",
      "urgency": "high",
      "sentiment": "neutral",
      "actions": [
        { "text": "Pick up Lucas at Escola Santi", "verb": "pick_up", "status": "pending", "assigned_to": null, "due_date": null }
      ],
      "entities": {
        "people": [{ "name": "Lucas", "relationship": null }],
        "places": ["Rua Peixoto 120", "Corifeu", "Escola Santi"],
        "amounts": [],
        "products": [],
        "organizations": ["Escola Santi"]
      },
      "dates": [
        { "original_text": "after four", "resolved_date": "2026-04-25", "resolved_time": "16:00", "is_all_day": false, "reminder_suggested": true }
      ],
      "follow_up_suggestions": ["Leave earlier?"] 
    }
  ]
}
```

### Fixture 26: Conference booth

**Input:** `Our booth is B17 next to Nubank and Itaú at Web Summit, staff badges under Felipe Rocha.`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "Our booth is B17 next to Nubank and Itaú at Web Summit, staff badges under Felipe Rocha.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Booth B17 by Nubank/Itaú, Web Summit; badges under Felipe Rocha",
  "segments": [
    {
      "text": "Booth B17 near Nubank and Itaú, Web Summit; staff badges: Felipe Rocha",
      "category": "event",
      "category_confidence": 0.9,
      "secondary_category": "location",
      "intent": "remember_info",
      "urgency": "medium",
      "sentiment": "neutral",
      "actions": [],
      "entities": {
        "people": [{ "name": "Felipe Rocha", "relationship": null }],
        "places": ["B17"],
        "amounts": [],
        "products": [],
        "organizations": ["Nubank", "Itaú", "Web Summit"]
      },
      "dates": [],
      "follow_up_suggestions": ["Add to calendar when dates confirmed"] 
    }
  ]
}
```

### Fixture 27: Family money

**Input:** `Minha tia Célia emprestou mil e duzentos reais pra reforma, sem juros, devolver até dezembro.`  
**Language:** PT  

**Expected:**

```json
{
  "transcription": "Minha tia Célia emprestou mil e duzentos reais pra reforma, sem juros, devolver até dezembro.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Empréstimo R$1200 tia Célia, reforma, sem juros, pagar até dezembro",
  "segments": [
    {
      "text": "Tia Célia emprestou R$1200 para reforma, sem juros, devolver até dezembro",
      "category": "financial",
      "category_confidence": 0.91,
      "secondary_category": "person",
      "intent": "track_status",
      "urgency": "medium",
      "sentiment": "positive",
      "actions": [
        { "text": "Pagar tia Célia R$1200", "verb": "repay", "status": "pending", "assigned_to": null, "due_date": "2026-12-31" }
      ],
      "entities": {
        "people": [{ "name": "Célia", "relationship": "aunt" }],
        "places": [],
        "amounts": [{ "value": "1200", "currency": "BRL" }],
        "products": [],
        "organizations": []
      },
      "dates": [
        { "original_text": "até dezembro", "resolved_date": "2026-12-31", "resolved_time": null, "is_all_day": true, "reminder_suggested": true }
      ],
      "follow_up_suggestions": ["Registrar nota promissória leve?"] 
    }
  ]
}
```

### Fixture 28: Real estate

**Input:** `The landlord at 402 Aurora Building is JMP Properties; emergency line ends in 88; parking is level P2 spot 14.`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "The landlord at 402 Aurora Building is JMP Properties; emergency line ends in 88; parking is level P2 spot 14.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "402 Aurora, JMP Properties, emergency *88, P2-14",
  "segments": [
    {
      "text": "Aurora Building 402: landlord JMP Properties; emergency line ends 88; parking P2 spot 14",
      "category": "location",
      "category_confidence": 0.88,
      "secondary_category": "general",
      "intent": "remember_info",
      "urgency": "none",
      "sentiment": "neutral",
      "actions": [],
      "entities": {
        "people": [],
        "places": ["402 Aurora Building", "P2 spot 14"],
        "amounts": [],
        "products": [],
        "organizations": ["JMP Properties"]
      },
      "dates": [],
      "follow_up_suggestions": ["Store in secure home note?"] 
    }
  ]
}
```

### Fixture 29: Conference call IDs

**Input:** `Zoom for QBR: ID 5551212, passcode 9F2, host is Lina from Product.`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "Zoom for QBR: ID 5551212, passcode 9F2, host is Lina from Product.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "QBR Zoom 5551212, pass 9F2, host Lina",
  "segments": [
    {
      "text": "QBR Zoom: ID 5551212, pass 9F2, host Lina (Product)",
      "category": "event",
      "category_confidence": 0.89,
      "secondary_category": "general",
      "intent": "remember_info",
      "urgency": "medium",
      "sentiment": "neutral",
      "actions": [],
      "entities": {
        "people": [{ "name": "Lina", "relationship": null }],
        "places": [],
        "amounts": [],
        "products": [],
        "organizations": ["Zoom", "Product"]
      },
      "dates": [],
      "follow_up_suggestions": ["Do not show passcode in screenshots"] 
    }
  ]
}
```

### Fixture 30: Restaurant allergy

**Input:** `At Fasano anotei: intolerância à lactose da minha acompanhante, falar com o sommelier antes do jantar.`  
**Language:** PT  

**Expected:**

```json
{
  "transcription": "At Fasano anotei: intolerância à lactose da minha acompanhante, falar com o sommelier antes do jantar.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Fasano: lactose intolerance for guest; sommelier before dinner",
  "segments": [
    {
      "text": "Fasano: acompanhante com intolerância à lactose; falar com sommelier antes do jantar",
      "category": "health",
      "category_confidence": 0.88,
      "secondary_category": "event",
      "intent": "do_something",
      "urgency": "high",
      "sentiment": "neutral",
      "actions": [
        { "text": "Informar sommelier sobre intolerância à lactose", "verb": "notify", "status": "pending", "assigned_to": null, "due_date": null }
      ],
      "entities": {
        "people": [],
        "places": ["Fasano"],
        "amounts": [],
        "products": [],
        "organizations": []
      },
      "dates": [],
      "follow_up_suggestions": ["Ligar com antecedência?"] 
    }
  ]
}
```

## 4. Dates & Time (10 examples)

### Fixture 31: ISO style

**Input:** `The warranty expires 2026-12-20; register the product before that on support.acme.com.`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "The warranty expires 2026-12-20; register the product before that on support.acme.com.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Warranty 2026-12-20; register on support.acme.com",
  "segments": [
    {
      "text": "Warranty until 2026-12-20; register on support.acme.com before",
      "category": "task",
      "category_confidence": 0.9,
      "secondary_category": "general",
      "intent": "do_something",
      "urgency": "low",
      "sentiment": "neutral",
      "actions": [
        { "text": "Register product on support.acme.com", "verb": "register", "status": "pending", "assigned_to": null, "due_date": "2026-12-19" }
      ],
      "entities": { "people": [], "places": [], "amounts": [], "products": [], "organizations": ["acme"] },
      "dates": [
        { "original_text": "2026-12-20", "resolved_date": "2026-12-20", "resolved_time": null, "is_all_day": true, "reminder_suggested": true }
      ],
      "follow_up_suggestions": ["Screenshot serial number"] 
    }
  ]
}
```

### Fixture 32: EOM vague

**Input:** `Fechar a sprint até o fim do mês, não aceitar escopo extra depois de dia 25.`  
**Language:** PT  

**Expected:**

```json
{
  "transcription": "Fechar a sprint até o fim do mês, não aceitar escopo extra depois de dia 25.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Fechar sprint fim do mês; congelar escopo após dia 25",
  "segments": [
    {
      "text": "Fechar sprint fim do mês; congelar escopo após dia 25",
      "category": "task",
      "category_confidence": 0.88,
      "secondary_category": "idea",
      "intent": "decide",
      "urgency": "high",
      "sentiment": "neutral",
      "actions": [
        { "text": "Close sprint", "verb": "close", "status": "pending", "assigned_to": null, "due_date": "2026-04-30" }
      ],
      "entities": { "people": [], "places": [], "amounts": [], "products": [], "organizations": [] },
      "dates": [
        { "original_text": "fim do mês", "resolved_date": "2026-04-30", "resolved_time": "18:00", "is_all_day": false, "reminder_suggested": true },
        { "original_text": "depois de dia 25", "resolved_date": "2026-04-25", "resolved_time": null, "is_all_day": true, "reminder_suggested": true }
      ],
      "follow_up_suggestions": ["Postar no canal da equipe?"] 
    }
  ]
}
```

### Fixture 33: In two weeks

**Input:** `Remind me in two weeks to follow up on the tax refund, reference number 88-RE-2023.`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "Remind me in two weeks to follow up on the tax refund, reference number 88-RE-2023.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Follow up tax refund in two weeks, ref 88-RE-2023",
  "segments": [
    {
      "text": "Follow up tax refund in two weeks, ref 88-RE-2023",
      "category": "task",
      "category_confidence": 0.9,
      "secondary_category": "financial",
      "intent": "do_something",
      "urgency": "medium",
      "sentiment": "neutral",
      "actions": [
        { "text": "Follow up on tax refund", "verb": "follow_up", "status": "pending", "assigned_to": null, "due_date": "2026-05-09" }
      ],
      "entities": { "people": [], "places": [], "amounts": [], "products": [], "organizations": [] },
      "dates": [
        { "original_text": "in two weeks", "resolved_date": "2026-05-09", "resolved_time": "10:00", "is_all_day": false, "reminder_suggested": true }
      ],
      "follow_up_suggestions": ["Save ref 88-RE-2023 in note"] 
    }
  ]
}
```

### Fixture 34: Last Tuesday ambiguous

**Input:** `I think we shipped last Tuesday, but finance said Wednesday—double-check the invoice timestamp.`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "I think we shipped last Tuesday, but finance said Wednesday—double-check the invoice timestamp.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Ambiguous ship day vs finance; verify invoice",
  "segments": [
    {
      "text": "Discrepancy: shipped Tuesday vs Wednesday per finance; verify invoice",
      "category": "task",
      "category_confidence": 0.86,
      "secondary_category": "financial",
      "intent": "decide",
      "urgency": "medium",
      "sentiment": "negative",
      "actions": [
        { "text": "Double-check invoice timestamp vs ship date", "verb": "verify", "status": "pending", "assigned_to": null, "due_date": null }
      ],
      "entities": { "people": [], "places": [], "amounts": [], "products": ["invoice"], "organizations": [] },
      "dates": [
        { "original_text": "last Tuesday (ambiguous year)", "resolved_date": "2026-04-22", "resolved_time": null, "is_all_day": true, "reminder_suggested": true }
      ],
      "follow_up_suggestions": ["Log exact timezone on invoice line"] 
    }
  ]
}
```

### Fixture 35: Noon and midnight

**Input:** `Submit before noon tomorrow; the batch job runs at midnight server time UTC.`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "Submit before noon tomorrow; the batch job runs at midnight server time UTC.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Submit by noon tomorrow; job midnight UTC",
  "segments": [
    {
      "text": "Submit before noon tomorrow; batch at midnight UTC",
      "category": "task",
      "category_confidence": 0.9,
      "secondary_category": "event",
      "intent": "do_something",
      "urgency": "high",
      "sentiment": "neutral",
      "actions": [
        { "text": "Submit before noon", "verb": "submit", "status": "pending", "assigned_to": null, "due_date": "2026-04-26" }
      ],
      "entities": { "people": [], "places": [], "amounts": [], "products": [], "organizations": [] },
      "dates": [
        { "original_text": "before noon tomorrow", "resolved_date": "2026-04-26", "resolved_time": "12:00", "is_all_day": false, "reminder_suggested": true },
        { "original_text": "midnight UTC", "resolved_date": "2026-04-26", "resolved_time": "00:00", "is_all_day": false, "reminder_suggested": true }
      ],
      "follow_up_suggestions": ["Clarify local vs UTC in UI"] 
    }
  ]
}
```

### Fixture 36: Aniversário dia 3

**Input:** `O aniversário dela é dia 3 de maio, mas esse ano cai em um domingo então a festa vai ser sábado dia 2.`  
**Language:** PT  

**Expected:**

```json
{
  "transcription": "O aniversário dela é dia 3 de maio, mas esse ano cai em um domingo então a festa vai ser sábado dia 2.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Aniversário 3 de maio; festa sábado 2/5 (domingo o dia 3)",
  "segments": [
    {
      "text": "Aniversário 3 de maio; festa sábado 2 (dia 3 é domingo)",
      "category": "event",
      "category_confidence": 0.9,
      "secondary_category": "person",
      "intent": "remember_info",
      "urgency": "low",
      "sentiment": "positive",
      "actions": [
        { "text": "Ir à festa no sábado", "verb": "attend", "status": "pending", "assigned_to": null, "due_date": "2026-05-02" }
      ],
      "entities": { "people": [], "places": [], "amounts": [], "products": [], "organizations": [] },
      "dates": [
        { "original_text": "3 de maio", "resolved_date": "2026-05-03", "resolved_time": null, "is_all_day": true, "reminder_suggested": true },
        { "original_text": "sábado dia 2", "resolved_date": "2026-05-02", "resolved_time": null, "is_all_day": true, "reminder_suggested": true }
      ],
      "follow_up_suggestions": ["Confirmar horário da festa"] 
    }
  ]
}
```

### Fixture 37: Q3 planning

**Input:** `Budget lock for Q3 is July 7; I need headcount ask in by June 10 COB.`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "Budget lock for Q3 is July 7; I need headcount ask in by June 10 COB.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Q3 budget lock Jul 7; headcount by Jun 10 COB",
  "segments": [
    {
      "text": "Q3 budget lock July 7; headcount submission June 10 COB",
      "category": "task",
      "category_confidence": 0.9,
      "secondary_category": "financial",
      "intent": "do_something",
      "urgency": "high",
      "sentiment": "neutral",
      "actions": [
        { "text": "Submit headcount ask", "verb": "submit", "status": "pending", "assigned_to": null, "due_date": "2026-06-10" }
      ],
      "entities": { "people": [], "places": [], "amounts": [], "products": [], "organizations": [] },
      "dates": [
        { "original_text": "July 7", "resolved_date": "2026-07-07", "resolved_time": null, "is_all_day": true, "reminder_suggested": true },
        { "original_text": "June 10 COB", "resolved_date": "2026-06-10", "resolved_time": "18:00", "is_all_day": false, "reminder_suggested": true }
      ],
      "follow_up_suggestions": ["Align with manager before COB?"] 
    }
  ]
}
```

### Fixture 38: Fortnight

**Input:** `The plumber said he'll return in a fortnight to install the new valve; that's roughly May 9.`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "The plumber said he'll return in a fortnight to install the new valve; that's roughly May 9.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Plumber return ~May 9 (fortnight) for valve",
  "segments": [
    {
      "text": "Plumber returns in a fortnight to install valve, ~May 9",
      "category": "event",
      "category_confidence": 0.88,
      "secondary_category": "task",
      "intent": "remember_info",
      "urgency": "medium",
      "sentiment": "neutral",
      "actions": [
        { "text": "Plumber to install new valve", "verb": "install", "status": "waiting", "assigned_to": null, "due_date": "2026-05-09" }
      ],
      "entities": { "people": [], "places": [], "amounts": [], "products": ["valve"], "organizations": [] },
      "dates": [
        { "original_text": "in a fortnight / May 9", "resolved_date": "2026-05-09", "resolved_time": "10:00", "is_all_day": false, "reminder_suggested": true }
      ],
      "follow_up_suggestions": ["Confirm morning slot?"] 
    }
  ]
}
```

### Fixture 39: 90 days

**Input:** `Trial ends in ninety days, mark day one as today in the app when I get home.`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "Trial ends in ninety days, mark day one as today in the app when I get home.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Trial 90d from today; set day-1 in app at home",
  "segments": [
    {
      "text": "Trial ends in 90 days; set day-1 in app at home",
      "category": "task",
      "category_confidence": 0.87,
      "secondary_category": "financial",
      "intent": "do_something",
      "urgency": "low",
      "sentiment": "neutral",
      "actions": [
        { "text": "Set trial start day in app", "verb": "configure", "status": "pending", "assigned_to": null, "due_date": "2026-04-25" }
      ],
      "entities": { "people": [], "places": [], "amounts": [], "products": [], "organizations": [] },
      "dates": [
        { "original_text": "today", "resolved_date": "2026-04-25", "resolved_time": null, "is_all_day": true, "reminder_suggested": true },
        { "original_text": "ninety days from today", "resolved_date": "2026-07-24", "resolved_time": null, "is_all_day": true, "reminder_suggested": true }
      ],
      "follow_up_suggestions": ["Calendar the trial end date"] 
    }
  ]
}
```

### Fixture 40: Amanhã cedo

**Input:** `Liga amanhã cedo, tipo umas 8, antes da reunião com o time de Portland.`  
**Language:** PT  

**Expected:**

```json
{
  "transcription": "Liga amanhã cedo, tipo umas 8, antes da reunião com o time de Portland.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Ligar amanhã ~8h; antes reunião Portland",
  "segments": [
    {
      "text": "Ligar amanhã cedo por volta das 8, antes reunião time Portland",
      "category": "task",
      "category_confidence": 0.88,
      "secondary_category": "event",
      "intent": "do_something",
      "urgency": "high",
      "sentiment": "neutral",
      "actions": [
        { "text": "Ligação (quem: implícito)", "verb": "call", "status": "pending", "assigned_to": null, "due_date": "2026-04-26" }
      ],
      "entities": { "people": [], "places": ["Portland"], "amounts": [], "products": [], "organizations": [] },
      "dates": [
        { "original_text": "amanhã cedo 8h", "resolved_date": "2026-04-26", "resolved_time": "08:00", "is_all_day": false, "reminder_suggested": true }
      ],
      "follow_up_suggestions": ["Especificar destinatário no próximo take"] 
    }
  ]
}
```

## 5. Ideas & Learning (5 examples)

### Fixture 41: App pivot

**Input:** `What if we made memories searchable by emotional tone, not just keyword—like a graph of how often I feel anxious about work?`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "What if we made memories searchable by emotional tone, not just keyword—like a graph of how often I feel anxious about work?",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Idea: search memories by emotional tone, anxiety/work graph",
  "segments": [
    {
      "text": "Idea: emotional-tone search; graph anxiety about work",
      "category": "idea",
      "category_confidence": 0.9,
      "secondary_category": "learning",
      "intent": "creative",
      "urgency": "none",
      "sentiment": "excited",
      "actions": [],
      "entities": { "people": [], "places": [], "amounts": [], "products": [], "organizations": [] },
      "dates": [],
      "follow_up_suggestions": ["Spike: sentiment index on memory table"] 
    }
  ]
}
```

### Fixture 42: Book note

**Input:** `Ler 'Thinking in Systems' da Donella Meadows, capítulo 2 fala de feedback loops, anotar pra discutir com o time.`  
**Language:** PT  

**Expected:**

```json
{
  "transcription": "Ler 'Thinking in Systems' da Donella Meadows, capítulo 2 fala de feedback loops, anotar pra discutir com o time.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Ler Meadows cap. 2, feedback loops, discutir com time",
  "segments": [
    {
      "text": "Ler Donella Meadows, Thinking in Systems, cap. 2 (feedback loops); discutir com time",
      "category": "learning",
      "category_confidence": 0.9,
      "secondary_category": "task",
      "intent": "do_something",
      "urgency": "low",
      "sentiment": "positive",
      "actions": [
        { "text": "Ler capítulo 2 e anotar feedback loops", "verb": "read", "status": "pending", "assigned_to": null, "due_date": null }
      ],
      "entities": { "people": [{ "name": "Donella Meadows", "relationship": "author" }], "places": [], "amounts": [], "products": ["Thinking in Systems"], "organizations": [] },
      "dates": [],
      "follow_up_suggestions": ["Criar card no board de leitura?"] 
    }
  ]
}
```

### Fixture 43: Design metaphor

**Input:** `Note for the deck: the onboarding flow should feel like adjusting a dimmer, not flipping a light switch—gradual and reversible.`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "Note for the deck: the onboarding flow should feel like adjusting a dimmer, not flipping a light switch—gradual and reversible.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Metaphor: onboarding = dimmer not switch, gradual, reversible",
  "segments": [
    {
      "text": "Onboarding = dimmer not switch, gradual, reversible (for deck)",
      "category": "idea",
      "category_confidence": 0.88,
      "secondary_category": "learning",
      "intent": "creative",
      "urgency": "none",
      "sentiment": "positive",
      "actions": [],
      "entities": { "people": [], "places": [], "amounts": [], "products": ["deck"], "organizations": [] },
      "dates": [],
      "follow_up_suggestions": ["Add to Figma comments"] 
    }
  ]
}
```

### Fixture 44: Research rabbit hole

**Input:** `Look up when Bloom's taxonomy was last revised for edtech—I'm suspicious people cite the old pyramid.`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "Look up when Bloom's taxonomy was last revised for edtech—I'm suspicious people cite the old pyramid.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Research: Bloom's taxonomy last revision, edtech citation drift",
  "segments": [
    {
      "text": "Research Bloom's taxonomy revision; old pyramid mis-citation",
      "category": "learning",
      "category_confidence": 0.86,
      "secondary_category": "idea",
      "intent": "do_something",
      "urgency": "low",
      "sentiment": "negative",
      "actions": [
        { "text": "Look up latest Bloom's taxonomy for edtech", "verb": "research", "status": "pending", "assigned_to": null, "due_date": null }
      ],
      "entities": { "people": [], "places": [], "amounts": [], "products": [], "organizations": [] },
      "dates": [],
      "follow_up_suggestions": ["Save official source link in note"] 
    }
  ]
}
```

### Fixture 45: Jingle

**Input:** `Melodia tonta: 'lembrete não é castigo, é costura no tempo' — talvez slogan interno, pedir pro marketing avaliar tom.`  
**Language:** PT  

**Expected:**

```json
{
  "transcription": "Melodia tonta: 'lembrete não é castigo, é costura no tempo' — talvez slogan interno, pedir pro marketing avaliar tom.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Slogan: lembrete = costura no tempo; marketing checar tom",
  "segments": [
    {
      "text": "Slogan candidato: lembrete como costura no tempo; validar com marketing",
      "category": "idea",
      "category_confidence": 0.85,
      "secondary_category": "task",
      "intent": "creative",
      "urgency": "none",
      "sentiment": "positive",
      "actions": [
        { "text": "Enviar slogan para marketing avaliar", "verb": "request_review", "status": "pending", "assigned_to": "marketing", "due_date": null }
      ],
      "entities": { "people": [], "places": [], "amounts": [], "products": [], "organizations": [] },
      "dates": [],
      "follow_up_suggestions": ["Checar se já existe frase similar"] 
    }
  ]
}
```

## 6. Health & Emotional (5 examples)

### Fixture 46: Sleep log

**Input:** `Slept only four hours, woke up at 2am with a racing mind about the launch; skipped breakfast.`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "Slept only four hours, woke up at 2am with a racing mind about the launch; skipped breakfast.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Poor sleep, 2am worry about launch, no breakfast",
  "segments": [
    {
      "text": "4h sleep, 2am anxiety about launch, skipped breakfast",
      "category": "health",
      "category_confidence": 0.9,
      "secondary_category": "general",
      "intent": "track_status",
      "urgency": "none",
      "sentiment": "anxious",
      "actions": [],
      "entities": { "people": [], "places": [], "amounts": [], "products": [], "organizations": [] },
      "dates": [
        { "original_text": "2am", "resolved_date": "2026-04-25", "resolved_time": "02:00", "is_all_day": false, "reminder_suggested": false }
      ],
      "follow_up_suggestions": ["Journaling before bed?", "Protein in morning?"] 
    }
  ]
}
```

### Fixture 47: Meds

**Input:** `Tomei losartana 50mg de manhã com café; pressão 118/78 agora, sem tontura.`  
**Language:** PT  

**Expected:**

```json
{
  "transcription": "Tomei losartana 50mg de manhã com café; pressão 118/78 agora, sem tontura.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Losartana 50mg manhã; PA 118/78, sem tontura",
  "segments": [
    {
      "text": "Losartana 50mg manhã com café; PA 118/78, sem tontura",
      "category": "health",
      "category_confidence": 0.9,
      "secondary_category": "general",
      "intent": "track_status",
      "urgency": "none",
      "sentiment": "neutral",
      "actions": [],
      "entities": { "people": [], "places": [], "amounts": [], "products": ["losartana 50mg"], "organizations": [] },
      "dates": [
        { "original_text": "agora", "resolved_date": "2026-04-25", "resolved_time": null, "is_all_day": true, "reminder_suggested": false }
      ],
      "follow_up_suggestions": ["Lembrete: isto é diário, não aconselhamento médico"] 
    }
  ]
}
```

### Fixture 48: Grief

**Input:** `One year since dad passed, I'm quieter than usual—grateful friends checked in, but I might cancel coffee.`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "One year since dad passed, I'm quieter than usual—grateful friends checked in, but I might cancel coffee.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Anniversary of dad's death, low energy, may cancel coffee",
  "segments": [
    {
      "text": "One year since dad's death, grateful for friends, may cancel social",
      "category": "health",
      "category_confidence": 0.86,
      "secondary_category": "person",
      "intent": "emotional",
      "urgency": "low",
      "sentiment": "negative",
      "actions": [
        { "text": "Cancel coffee if needed", "verb": "cancel", "status": "pending", "assigned_to": null, "due_date": null }
      ],
      "entities": { "people": [{ "name": "dad", "relationship": "father" }], "places": [], "amounts": [], "products": [], "organizations": [] },
      "dates": [],
      "follow_up_suggestions": ["Gentle self permission to rest"] 
    }
  ]
}
```

### Fixture 49: Workout

**Input:** `Corrida 5k em 28 min, FC média 152, dói um pouco o joelho esquerdo no final.`  
**Language:** PT  

**Expected:**

```json
{
  "transcription": "Corrida 5k em 28 min, FC média 152, dói um pouco o joelho esquerdo no final.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "5k em 28min, FC 152, dor leve joelho esq.",
  "segments": [
    {
      "text": "Run 5k, 28 min, HR avg 152, mild L knee end",
      "category": "health",
      "category_confidence": 0.9,
      "secondary_category": "task",
      "intent": "track_status",
      "urgency": "low",
      "sentiment": "positive",
      "actions": [],
      "entities": { "people": [], "places": [], "amounts": [], "products": [], "organizations": [] },
      "dates": [
        { "original_text": "hoje (implícito)", "resolved_date": "2026-04-25", "resolved_time": null, "is_all_day": true, "reminder_suggested": false }
      ],
      "follow_up_suggestions": ["Anotar tênis usados; alongar pós?"] 
    }
  ]
}
```

### Fixture 50: Social battery

**Input:** `Feeling over-peopled after three back-to-back calls; I need a solo walk, no screen tonight.`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "Feeling over-peopled after three back-to-back calls; I need a solo walk, no screen tonight.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Social drain after calls; plan solo walk, screen break tonight",
  "segments": [
    {
      "text": "Over-peopled; solo walk, no screen tonight",
      "category": "health",
      "category_confidence": 0.88,
      "secondary_category": "task",
      "intent": "emotional",
      "urgency": "medium",
      "sentiment": "negative",
      "actions": [
        { "text": "Solo walk, no screen tonight", "verb": "rest", "status": "pending", "assigned_to": null, "due_date": "2026-04-25" }
      ],
      "entities": { "people": [], "places": [], "amounts": [], "products": [], "organizations": [] },
      "dates": [
        { "original_text": "tonight", "resolved_date": "2026-04-25", "resolved_time": "20:00", "is_all_day": false, "reminder_suggested": true }
      ],
      "follow_up_suggestions": ["20 min block on calendar?"] 
    }
  ]
}
```

## 7. Financial (5 examples)

### Fixture 51: Stock quote

**Input:** `NVDA closed at 900 something after hours, I rounded to 15 shares in the spreadsheet, not tax advice, just a note.`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "NVDA closed at 900 something after hours, I rounded to 15 shares in the spreadsheet, not tax advice, just a note.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "NVDA ~900 AH; 15 shares in sheet; not advice",
  "segments": [
    {
      "text": "NVDA ~$900 after hours; 15 shares logged (not advice)",
      "category": "financial",
      "category_confidence": 0.86,
      "secondary_category": "idea",
      "intent": "remember_info",
      "urgency": "none",
      "sentiment": "neutral",
      "actions": [],
      "entities": { "people": [], "places": [], "amounts": [{ "value": "900", "currency": "USD" }], "products": ["NVDA"], "organizations": [] },
      "dates": [
        { "original_text": "after hours (today)", "resolved_date": "2026-04-25", "resolved_time": null, "is_all_day": true, "reminder_suggested": false }
      ],
      "follow_up_suggestions": ["Not financial or tax advice"] 
    }
  ]
}
```

### Fixture 52: Boleto

**Input:** `Boleto do condomínio vence dia 5, linha digitável anotei no Caderno, valor mil e oitocentos.`  
**Language:** PT  

**Expected:**

```json
{
  "transcription": "Boleto do condomínio vence dia 5, linha digitável anotei no Caderno, valor mil e oitocentos.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Boleto condomínio, vence 5, R$1800, linha no caderno",
  "segments": [
    {
      "text": "Boleto condomínio vence dia 5, R$1800, linha digitável no caderno",
      "category": "financial",
      "category_confidence": 0.91,
      "secondary_category": "task",
      "intent": "do_something",
      "urgency": "high",
      "sentiment": "neutral",
      "actions": [
        { "text": "Pagar boleto condomínio", "verb": "pay", "status": "pending", "assigned_to": null, "due_date": "2026-05-05" }
      ],
      "entities": { "people": [], "places": [], "amounts": [{ "value": "1800", "currency": "BRL" }], "products": ["boleto condomínio"], "organizations": [] },
      "dates": [
        { "original_text": "vence dia 5", "resolved_date": "2026-05-05", "resolved_time": null, "is_all_day": true, "reminder_suggested": true }
      ],
      "follow_up_suggestions": ["Scan do boleto no cofre?"] 
    }
  ]
}
```

### Fixture 53: Budget cap

**Input:** `Keep dining out under two hundred this week; we already hit one forty on Wednesday.`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "Keep dining out under two hundred this week; we already hit one forty on Wednesday.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Dining budget <200 for week; 140 used by Wed",
  "segments": [
    {
      "text": "Dining out under $200 this week, spent $140 by Wednesday",
      "category": "financial",
      "category_confidence": 0.9,
      "secondary_category": "task",
      "intent": "track_status",
      "urgency": "medium",
      "sentiment": "neutral",
      "actions": [],
      "entities": { "people": [], "places": [], "amounts": [{ "value": "200", "currency": "USD" }, { "value": "140", "currency": "USD" }], "products": [], "organizations": [] },
      "dates": [
        { "original_text": "this week", "resolved_date": "2026-04-25", "resolved_time": null, "is_all_day": true, "reminder_suggested": true }
      ],
      "follow_up_suggestions": ["Update tracker app"] 
    }
  ]
}
```

### Fixture 54: Reembolso

**Input:** `A empresa aprovou reembolso de 420 reais do curso, cai na folha de maio, protocolo 7781.`  
**Language:** PT  

**Expected:**

```json
{
  "transcription": "A empresa aprovou reembolso de 420 reais do curso, cai na folha de maio, protocolo 7781.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Reembolso R$420 aprovado; folha maio, prot. 7781",
  "segments": [
    {
      "text": "Reembolso R$420 curso aprovado, pagamento folha maio, protocolo 7781",
      "category": "financial",
      "category_confidence": 0.91,
      "secondary_category": "learning",
      "intent": "track_status",
      "urgency": "low",
      "sentiment": "positive",
      "actions": [
        { "text": "Watch payroll for R$420 reimbursement", "verb": "verify", "status": "waiting", "assigned_to": null, "due_date": "2026-05-30" }
      ],
      "entities": { "people": [], "places": [], "amounts": [{ "value": "420", "currency": "BRL" }], "products": ["curso"], "organizations": [] },
      "dates": [
        { "original_text": "folha de maio", "resolved_date": "2026-05-30", "resolved_time": null, "is_all_day": true, "reminder_suggested": true }
      ],
      "follow_up_suggestions": ["File protocol 7781 in expense folder"] 
    }
  ]
}
```

### Fixture 55: Crypto self-note

**Input:** `Moved half a coin to cold storage, tx id starts with 0f3, gas was ridiculous—this is a personal log not advice.`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "Moved half a coin to cold storage, tx id starts with 0f3, gas was ridiculous—this is a personal log not advice.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Self-log: move to cold storage, tx 0f3…, high gas; not advice",
  "segments": [
    {
      "text": "Self-log: part coin to cold storage, tx 0f3…, high gas",
      "category": "financial",
      "category_confidence": 0.85,
      "secondary_category": "general",
      "intent": "track_status",
      "urgency": "none",
      "sentiment": "negative",
      "actions": [],
      "entities": { "people": [], "places": ["cold storage"], "amounts": [], "products": ["coin"], "organizations": [] },
      "dates": [
        { "original_text": "today (implicit)", "resolved_date": "2026-04-25", "resolved_time": null, "is_all_day": true, "reminder_suggested": false }
      ],
      "follow_up_suggestions": ["This is not financial advice"] 
    }
  ]
}
```

## 8. Edge cases (5 examples)

### Fixture 56: Minimal filler

**Input:** `hmm`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "hmm",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Filler, no clear action",
  "segments": [
    {
      "text": "hmm",
      "category": "general",
      "category_confidence": 0.4,
      "secondary_category": null,
      "intent": "emotional",
      "urgency": "none",
      "sentiment": "neutral",
      "actions": [],
      "entities": { "people": [], "places": [], "amounts": [], "products": [], "organizations": [] },
      "dates": [],
      "follow_up_suggestions": ["Rerecord?"] 
    }
  ]
}
```

### Fixture 57: Pure anxiety

**Input:** `I'm feeling really anxious today`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "I'm feeling really anxious today",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Anxiety today",
  "segments": [
    {
      "text": "Feeling very anxious today",
      "category": "health",
      "category_confidence": 0.9,
      "secondary_category": "general",
      "intent": "emotional",
      "urgency": "none",
      "sentiment": "anxious",
      "actions": [],
      "entities": { "people": [], "places": [], "amounts": [], "products": [], "organizations": [] },
      "dates": [
        { "original_text": "today", "resolved_date": "2026-04-25", "resolved_time": null, "is_all_day": true, "reminder_suggested": false }
      ],
      "follow_up_suggestions": ["Grounding walk?", "Box breathing 4-4-4-4?"] 
    }
  ]
}
```

### Fixture 58: Mixed EN/PT

**Input:** `I need to comprar something at the farmácia`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "I need to comprar something at the farmácia",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Buy something at the pharmacy",
  "segments": [
    {
      "text": "Buy something at the pharmacy",
      "category": "shopping",
      "category_confidence": 0.9,
      "secondary_category": "task",
      "intent": "do_something",
      "urgency": "low",
      "sentiment": "neutral",
      "actions": [
        { "text": "Buy something at the farmácia", "verb": "buy", "status": "pending", "assigned_to": null, "due_date": null }
      ],
      "entities": { "people": [], "places": ["farmácia"], "amounts": [], "products": [], "organizations": [] },
      "dates": [],
      "follow_up_suggestions": ["Add specific item?"] 
    }
  ]
}
```

### Fixture 59: Long single topic (200+ words, do not split)

**Input:** `I've been thinking a lot about turning the spare room into a small home office and I want to get it right because I work from home three days a week and the kitchen table is no longer sustainable for video calls, the light is wrong and the chair hurts my back after two hours, so the plan is to measure everything this weekend, write down the wall where the window faces east which is good in the morning but I might need a blind for the afternoon glare on the monitor, I want a desk that is at most one meter twenty deep so the room still feels open, maybe a sit-stand frame if the budget allows but if not a solid wood top with a simple drawer, cable management has to be inside a channel or raceway so I am not looking at a mess on camera, and I will paint before bringing furniture, probably a warm white not cold gray, and for sound I will add a small rug and maybe a soft panel behind me so clients do not hear echo, the budget ceiling is about three thousand in local currency and I will compare three quotes from carpenters, not big chains, and if anything feels off I will pause rather than rush because this is the room I will spend the most time in for the next two years, so step one is measure, step two is sketch layout, step three is paint, step four is install electrics and desk, and only then monitors and accessories.`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "I've been thinking a lot about turning the spare room into a small home office and I want to get it right because I work from home three days a week and the kitchen table is no longer sustainable for video calls, the light is wrong and the chair hurts my back after two hours, so the plan is to measure everything this weekend, write down the wall where the window faces east which is good in the morning but I might need a blind for the afternoon glare on the monitor, I want a desk that is at most one meter twenty deep so the room still feels open, maybe a sit-stand frame if the budget allows but if not a solid wood top with a simple drawer, cable management has to be inside a channel or raceway so I am not looking at a mess on camera, and I will paint before bringing furniture, probably a warm white not cold gray, and for sound I will add a small rug and maybe a soft panel behind me so clients do not hear echo, the budget ceiling is about three thousand in local currency and I will compare three quotes from carpenters, not big chains, and if anything feels off I will pause rather than rush because this is the room I will spend the most time in for the next two years, so step one is measure, step two is sketch layout, step three is paint, step four is install electrics and desk, and only then monitors and accessories.",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Plan to convert spare room into WFH office: measure, light, desk ≤1.2m, cable mgmt, paint, acoustics, ~3k budget, phased steps",
  "segments": [
    {
      "text": "Home office in spare room: E-window light, blind for glare, desk max 1.2m deep, sit-stand if budget, cable channels, warm white paint, rug/acoustic panel, cap ~3k, compare 3 carpenter quotes, phased: measure → sketch → paint → electrics+desk → gear",
      "category": "idea",
      "category_confidence": 0.86,
      "secondary_category": "task",
      "intent": "decide",
      "urgency": "low",
      "sentiment": "positive",
      "actions": [
        { "text": "Measure spare room this weekend", "verb": "measure", "status": "pending", "assigned_to": null, "due_date": "2026-04-26" },
        { "text": "Sketch office layout", "verb": "sketch", "status": "pending", "assigned_to": null, "due_date": null },
        { "text": "Get three carpenter quotes (non-chain)", "verb": "request_quotes", "status": "pending", "assigned_to": null, "due_date": null }
      ],
      "entities": {
        "people": [],
        "places": ["spare room", "kitchen (current setup)"],
        "amounts": [{ "value": "3000", "currency": "local" }],
        "products": ["desk", "blind", "rug", "acoustic panel"],
        "organizations": []
      },
      "dates": [
        { "original_text": "this weekend (measure)", "resolved_date": "2026-04-26", "resolved_time": null, "is_all_day": true, "reminder_suggested": true }
      ],
      "follow_up_suggestions": ["Create checklist in task board", "Save paint swatches"] 
    }
  ]
}
```

### Fixture 60: Supersedes prior memory (conflict / correction)

**Input:** `Actually the meeting is at 4pm not 3pm`  
**Language:** EN  

**Expected:**

```json
{
  "transcription": "Actually the meeting is at 4pm not 3pm",
  "is_single_topic": true,
  "is_multi_segment": false,
  "segment_count": 1,
  "summary": "Correct meeting time to 4pm (replaces 3pm)",
  "segments": [
    {
      "text": "Meeting time corrected to 4pm (was 3pm)",
      "category": "event",
      "category_confidence": 0.88,
      "secondary_category": "task",
      "intent": "do_something",
      "urgency": "high",
      "sentiment": "neutral",
      "actions": [
        { "text": "Update meeting to 16:00", "verb": "reschedule", "status": "pending", "assigned_to": null, "due_date": null }
      ],
      "entities": { "people": [], "places": [], "amounts": [], "products": [], "organizations": [] },
      "dates": [
        { "original_text": "4pm", "resolved_date": "2026-04-25", "resolved_time": "16:00", "is_all_day": false, "reminder_suggested": true }
      ],
      "follow_up_suggestions": [
        "Link to previous memory: supersede 15:00",
        "If calendar linked, move event from 3pm to 4pm"
      ]
    }
  ]
}
```

**Conflict semantics (test harness):** The segment implies a **supersession** of an earlier time (15:00). Pipeline or post-step should emit a **relation** of type `contradiction` or `update` to the prior memory id when resolution runs (`AI-CONTRACT` relation layer). Fixture asserts copy and `follow_up_suggestions` for correction UX.

---

## Summary Table

| Range | Category |
|------|----------|
| 1–10 | Tasks |
| 11–20 | Multi-topic splitting |
| 21–30 | People & entities |
| 31–40 | Dates & time |
| 41–45 | Ideas & learning |
| 46–50 | Health & emotional |
| 51–55 | Financial |
| 56–60 | Edge cases |

**Total:** 60 fixtures.
