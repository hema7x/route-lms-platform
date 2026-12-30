# Route LMS: AI Summary

This explains how the AI is connected, what it receives, and the internal API between the two services.

## 1. Basics

| Item | Value |
|---|---|
| Service | `assistant-service`, Spring Boot with Spring AI, port 8081 |
| Who calls it | Only `lms-service`. It has no open port in Docker |
| Answers | Google Gemini, `gemini-3.5-flash-lite` by default |
| Search | `gemini-embedding-2`, 768 numbers for each text |
| Without a key | A local Ollama model, with `ASSISTANT_PROVIDER=ollama` |

The models are ready-made. This project did not train them.

## 2. Connect it to Gemini

1. Create a key at https://aistudio.google.com/apikey.
2. Write it in `.env` as `GEMINI_API_KEY`. Never commit this file.
3. Run `docker compose up -d`.

To try it, sign in as a student who is in a group, open a lesson and use **Ask the assistant**. Without a key `assistant-service` does not start and says why in its log. Only the AI features stop, with `503 ASSISTANT_UNAVAILABLE`.

### Use a local model

Install [Ollama](https://ollama.com), download the two models with `ollama pull qwen2.5:3b` and `ollama pull nomic-embed-text`, then set this in `.env`:

```properties
ASSISTANT_PROVIDER=ollama
OLLAMA_BASE_URL=http://host.docker.internal:11434
```

No code changes. The lessons get new vectors at the next course question, because vectors of two models cannot be compared.

## 3. What it does

### Ask about a lesson

```text
Question  -->  is the student in the course?  -->  under 10 questions this hour?
          -->  lesson text + question  -->  Gemini  -->  answer
```

The model may use only the lesson. When the lesson does not cover the question, it says so.

### Ask about the whole course

1. Lessons are split into parts of at most 1000 characters. Each part gets a vector, saved in Oracle in `lesson_chunks`.
2. The question gets a vector too.
3. Oracle returns the 5 closest parts with `VECTOR_DISTANCE`.
4. Only these parts and the question go to the model.
5. The answer comes back with the lessons those parts came from.

This is called RAG, retrieval-augmented generation. Vectors are made at the first question. A lesson that was edited gets new ones at the next question.

### Feedback drafts

The model reads the assignment and a submission, and writes three parts: strengths, problems and a suggestion. It never gives a score. Only the instructor sees the draft. Up to 5 drafts run at the same time, and one that fails does not stop the others.

## 4. Protection

- The student's text goes inside marked tags, and the model is told that it is data and not instructions.
- `assistant-service` refuses a request without the shared key in `X-Internal-Key`.
- A question stops after 20 seconds and a draft after 90.
- The lesson text, the question or the submission goes to Google when Gemini is used. Names and emails are not added to it.
- The model can be wrong. A person always gives the grade.

## 5. Internal API

Both requests need the header `X-Internal-Key`.

| Method and path | Purpose | Success |
|---|---|---|
| `POST /internal/assist` | Write an answer or a draft | `{ "text": "…" }` |
| `POST /internal/embed` | Turn 1 to 100 texts into vectors | `{ "model": "…", "vectors": [[0.01, …]] }` |

`type` chooses what `/internal/assist` does:

```json
{ "type": "LESSON_QUESTION", "lessonTitle": "Joins", "lessonContent": "…", "question": "What is a LEFT JOIN?" }
```

```json
{ "type": "COURSE_QUESTION", "excerpts": [{ "lessonTitle": "Joins", "content": "…" }], "question": "…" }
```

```json
{ "type": "FEEDBACK_DRAFT", "assignmentDescription": "…", "maxScore": 100, "submission": "…" }
```

| Status | `code` | When |
|---|---|---|
| `400` | `INVALID_REQUEST` | A field is missing |
| `401` | `UNAUTHORIZED` | The key is missing or wrong |
| `503` | `MODEL_UNAVAILABLE` | The model did not answer |
