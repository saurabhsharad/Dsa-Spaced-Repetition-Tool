# DSA Spaced Repetition Tool

A Spring Boot app for revising Data Structures & Algorithms problems using spaced repetition, with an AI hint assistant grounded in a curated set of reference problems (RAG).

## Features

- **Problem tracking**: log problems with topic, difficulty, link and notes.
- **Spaced repetition**: each problem gets a revision schedule; the dashboard shows what's due today.
- **Hints in three levels**: a Socratic nudge, then the key insight, then an approach outline. Gemini hints are saved per problem and level, so asking again costs no API call. If Gemini is down or out of quota, the app shows the closest similar problem's reference hint instead of an error.
- **AI hints (RAG)**: when you're stuck, the app finds similar reference problems by meaning (Gemini embeddings + tag matching) and asks Gemini for a short Socratic hint, a nudge rather than the solution. Retrieval quality is measured with an evaluation set (see [docs/EVALS.md](docs/EVALS.md)).

## Tech stack

Java 22 · Spring Boot 4 · Spring Data JPA · MySQL · Thymeleaf · Google Gemini API

## How the hint feature works

```
hints.txt ──(startup)──▶ hint_reference table ──▶ Gemini embeddings, stored as vectors in MySQL

problem (title + topic + notes) ──▶ query embedding ──▶ score every entry:
        0.8 × cosine similarity + 0.2 × tag match   (own entry excluded)
    ──▶ top 3 ──▶ prompt with their hint approaches ──▶ Gemini ──▶ Socratic hint
```

If the embedding API is unavailable, retrieval falls back to tag matching so hints keep working. Set `hints.retriever=tag` to use the baseline.

## Getting started

### Prerequisites

- JDK 22+
- MySQL 8 running locally, with a database named `dsa_revision`
- A Gemini API key

### Configuration

All secrets come from environment variables. See [`.env.example`](.env.example).

| Variable | Default | Description |
|---|---|---|
| `DB_URL` | `jdbc:mysql://localhost:3306/dsa_revision` | JDBC URL |
| `DB_USERNAME` | `root` | Database user |
| `DB_PASSWORD` | none (required) | Database password |
| `GEMINI_API_KEY` | none (required) | Gemini API key |

### Run

```bash
export DB_PASSWORD=your_password
export GEMINI_API_KEY=your_key
./mvnw spring-boot:run
```

Then open http://localhost:8080.

## Roadmap

- [x] Evaluation harness for retrieval and hint quality (Hit@3, MRR, LLM-as-judge); see [docs/EVALS.md](docs/EVALS.md)
- [x] Embedding-based retrieval with combined semantic and tag ranking
- [x] Hints in stages, with caching and a fallback
- [ ] SM-2 scheduling with graded reviews and review history
- [ ] Docker Compose, CI, deployment
