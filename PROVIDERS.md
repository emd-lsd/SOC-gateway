PROVIDERS:

1. OpenRouter: 
Полезные ссылки:
   https://openrouter.ai/docs/quickstart
   https://openrouter.ai/docs/guides/overview/models



models:

gpt-oss-120b:free, OpenInference (Provider?), интерфейс работы через openai.
https://openrouter.ai/openai/gpt-oss-120b:free/providers

```json
{
"id": "openai/gpt-oss-120b:free",
"canonical_slug": "openai/gpt-oss-120b",
"hugging_face_id": "openai/gpt-oss-120b",
"name": "OpenAI: gpt-oss-120b (free)",
"created": 1754414231,
"description": "gpt-oss-120b is an open-weight, 117B-parameter Mixture-of-Experts (MoE) language model from OpenAI designed for high-reasoning, agentic, and general-purpose production use cases. It activates 5.1B parameters per forward pass and is optimized...",
"context_length": 131072,
"architecture": {
"modality": "text->text",
"input_modalities": [
"text"
],
"output_modalities": [
"text"
],
"tokenizer": "GPT",
"instruct_type": null
},
"pricing": {
"prompt": "0",
"completion": "0"
},
"top_provider": {
"context_length": 131072,
"max_completion_tokens": 131072,
"is_moderated": true
},
"per_request_limits": null,
"supported_parameters": [
"include_reasoning",
"max_tokens",
"reasoning",
"seed",
"stop",
"temperature",
"tool_choice",
"tools"
],
"default_parameters": {
"temperature": null,
"top_p": null,
"frequency_penalty": null
},
"supported_voices": null,
"knowledge_cutoff": "2024-06-30",
"expiration_date": null,
"links": {
"details": "/api/v1/models/openai/gpt-oss-120b/endpoints"
}
}
```

gpt-oss-20b:free, OpenInference(Provider?), интерфейс через Openai клиента
https://openrouter.ai/openai/gpt-oss-20b:free/api

```json
{
      "id": "openai/gpt-oss-20b:free",
      "canonical_slug": "openai/gpt-oss-20b",
      "hugging_face_id": "openai/gpt-oss-20b",
      "name": "OpenAI: gpt-oss-20b (free)",
      "created": 1754414229,
      "description": "gpt-oss-20b is an open-weight 21B parameter model released by OpenAI under the Apache 2.0 license. It uses a Mixture-of-Experts (MoE) architecture with 3.6B active parameters per forward pass, optimized for...",
      "context_length": 131072,
      "architecture": {
        "modality": "text->text",
        "input_modalities": [
          "text"
        ],
        "output_modalities": [
          "text"
        ],
        "tokenizer": "GPT",
        "instruct_type": null
      },
      "pricing": {
        "prompt": "0",
        "completion": "0"
      },
      "top_provider": {
        "context_length": 131072,
        "max_completion_tokens": 8192,
        "is_moderated": true
      },
      "per_request_limits": null,
      "supported_parameters": [
        "include_reasoning",
        "max_tokens",
        "reasoning",
        "seed",
        "stop",
        "temperature",
        "tool_choice",
        "tools"
      ],
      "default_parameters": {
        "temperature": null,
        "top_p": null,
        "frequency_penalty": null
      },
      "supported_voices": null,
      "knowledge_cutoff": "2024-06-30",
      "expiration_date": null,
      "links": {
        "details": "/api/v1/models/openai/gpt-oss-20b/endpoints"
      }
}
```

google/gemma-4-31b-it:free Google AI Studio (Provider), Интерфейс хз через кого
https://openrouter.ai/google/gemma-4-31b-it:free

```json
{
      "id": "google/gemma-4-31b-it:free",
      "canonical_slug": "google/gemma-4-31b-it-20260402",
      "hugging_face_id": "google/gemma-4-31B-it",
      "name": "Google: Gemma 4 31B (free)",
      "created": 1775148486,
      "description": "Gemma 4 31B Instruct is Google DeepMind's 30.7B dense multimodal model supporting text and image input with text output. Features a 256K token context window, configurable thinking/reasoning mode, native function...",
      "context_length": 262144,
      "architecture": {
        "modality": "text+image+video->text",
        "input_modalities": [
          "image",
          "text",
          "video"
        ],
        "output_modalities": [
          "text"
        ],
        "tokenizer": "Gemma",
        "instruct_type": null
      },
      "pricing": {
        "prompt": "0",
        "completion": "0"
      },
      "top_provider": {
        "context_length": 262144,
        "max_completion_tokens": 32768,
        "is_moderated": false
      },
      "per_request_limits": null,
      "supported_parameters": [
        "include_reasoning",
        "max_tokens",
        "reasoning",
        "response_format",
        "seed",
        "temperature",
        "tool_choice",
        "tools",
        "top_p"
      ],
      "default_parameters": {
        "temperature": 1,
        "top_p": 0.95,
        "top_k": 64,
        "frequency_penalty": null,
        "presence_penalty": null,
        "repetition_penalty": null
      },
      "supported_voices": null,
      "knowledge_cutoff": null,
      "expiration_date": null,
      "links": {
        "details": "/api/v1/models/google/gemma-4-31b-it-20260402/endpoints"
      }
}
```

z-ai/glm-4.5-air:free Z.ai (Provider) интерфейс хз какой
https://openrouter.ai/z-ai/glm-4.5-air:free

```json
{
      "id": "z-ai/glm-4.5-air:free",
      "canonical_slug": "z-ai/glm-4.5-air",
      "hugging_face_id": "zai-org/GLM-4.5-Air",
      "name": "Z.ai: GLM 4.5 Air (free)",
      "created": 1753471258,
      "description": "GLM-4.5-Air is the lightweight variant of our latest flagship model family, also purpose-built for agent-centric applications. Like GLM-4.5, it adopts the Mixture-of-Experts (MoE) architecture but with a more compact parameter...",
      "context_length": 131072,
      "architecture": {
        "modality": "text->text",
        "input_modalities": [
          "text"
        ],
        "output_modalities": [
          "text"
        ],
        "tokenizer": "Other",
        "instruct_type": null
      },
      "pricing": {
        "prompt": "0",
        "completion": "0"
      },
      "top_provider": {
        "context_length": 131072,
        "max_completion_tokens": 96000,
        "is_moderated": false
      },
      "per_request_limits": null,
      "supported_parameters": [
        "include_reasoning",
        "max_tokens",
        "reasoning",
        "temperature",
        "tool_choice",
        "tools",
        "top_p"
      ],
      "default_parameters": {
        "temperature": 0.75,
        "top_p": null,
        "frequency_penalty": null
      },
      "supported_voices": null,
      "knowledge_cutoff": "2024-12-31",
      "expiration_date": null,
      "links": {
        "details": "/api/v1/models/z-ai/glm-4.5-air/endpoints"
      }
}
```

Пример работы с моделями через OpenAI sdk на питоне
"Using the OpenAI SDK
You can also use the OpenAI SDK pointed at OpenRouter as a drop-in replacement. This is useful if you have existing code built on the OpenAI SDK and want to access OpenRouter’s model catalog without changing your code structure."
```python
from openai import OpenAI

client = OpenAI(
  base_url="https://openrouter.ai/api/v1",
  api_key="<OPENROUTER_API_KEY>",
)

completion = client.chat.completions.create(
  extra_headers={
    "HTTP-Referer": "<YOUR_SITE_URL>", # Optional. Site URL for rankings on openrouter.ai.
    "X-OpenRouter-Title": "<YOUR_SITE_NAME>", # Optional. Site title for rankings on openrouter.ai.
  },
  model="openai/gpt-5.2",
  messages=[
    {
      "role": "user",
      "content": "What is the meaning of life?"
    }
  ]
)

print(completion.choices[0].message.content)

```




