# DSA Spaced Repetition Tool

[![CI](https://github.com/saurabhsharad/Dsa-Spaced-Repetition-Tool/actions/workflows/ci.yml/badge.svg)](https://github.com/saurabhsharad/Dsa-Spaced-Repetition-Tool/actions/workflows/ci.yml)

A Spring Boot app for revising Data Structures & Algorithms problems using spaced repetition, with an AI hint assistant grounded in a curated set of reference problems (RAG). Retrieval quality is measured, not guessed: embeddings raised Hit@3 from **0.55 to 1.00** over a tag-matching baseline.

## Features

- **Problem tracking**: log problems with topic, difficulty, link and notes.
- **Spaced repetition**: each problem gets a revision schedule; the dashboard shows what's due today.
- **AI hints (RAG)**: when you're stuck, the app finds similar reference problems by meaning (Gemini embeddings + tag matching) and asks Gemini for a Socratic hint, a nudge rather than the solution.
- **Hints in three levels**: a nudge, then the key insight, then an approach outline. Each level builds on the hints already shown.
- **Works without the AI**: Gemini hints are saved per problem and level, so asking again costs no API call. If Gemini is down, out of quota or not configured, the app shows the closest similar problem's reference hint instead of an error.
- **Related problems** on each problem page, from the same retrieval.

## Tech stack

Java 22 · Spring Boot 4 · Spring Data JPA · MySQL · Thymeleaf · Google Gemini API (generation + embeddings) · JUnit 5 · Testcontainers · Docker · GitHub Actions

## Architecture

```mermaid
flowchart LR
    UI[Thymeleaf dashboard] -->|GET /problems/id/hint?level=n| HS[HintService]
    HS -->|1. saved hint?| GH[(generated_hint)]
    HS -->|2. retrieve top 3| R[EmbeddingHintRetriever]
    R -->|vectors| HR[(hint_reference<br/>20 problems + embeddings)]
    R -.->|API error| T[TagHintRetriever]
    HS -->|3. prompt with similar problems<br/>and earlier hints| G[Gemini generateContent]
    G -.->|failure| F[Reference-hint fallback]
    G -->|save| GH
```

**Retrieval:** at startup, `hints.txt` is loaded into `hint_reference` and each entry is embedded once with `gemini-embedding-2` (vectors stored in MySQL). For a problem, the title, topic and notes are embedded and every entry is scored as `0.8 × cosine similarity + 0.2 × tag match`, excluding the problem's own entry. The top 3 go into the prompt.

### Design decisions

- **Embeddings in Java, no vector database.** Up to a few thousand vectors fit in memory, and a brute-force cosine scan over 1,000 of them takes about a millisecond. A vector DB would add an operational dependency with no measurable gain at this size.
- **Hybrid score.** Pure cosine scores sit in a narrow band (0.63–0.78), so a small tag-match boost breaks ties toward the right technique.
- **Cache generated hints.** The Gemini free tier allows about 20 requests a day; saving hints per problem and level makes repeat requests free and keeps answers stable.
- **Degrade, don't fail.** Every external call has a fallback: embeddings → tag matching, generation → the reference hint of the closest problem. Fallbacks are not cached, so the next request tries Gemini again.

## Evaluation

The RAG pipeline has its own evaluation harness: 22 test problems that are not in the corpus, scored for retrieval and hint quality. Full method, results and caveats in [docs/EVALS.md](docs/EVALS.md).

| Retriever | Hit@3 | MRR@3 | Recall@3 | Empty retrievals |
|---|---|---|---|---|
| Tag `LIKE %topic%` (baseline) | 0.55 | 0.44 | 0.42 | 45% |
| Embeddings + tag boost | **1.00** | **0.95** | **0.89** | **0%** |

## Getting started

### Quick start with Docker

```bash
docker compose up --build
```

Then open http://localhost:8080. This starts MySQL and the app together. It runs without a Gemini key (using the fallbacks); for AI hints, put `GEMINI_API_KEY=your_key` in a `.env` file first.

### Run locally

Prerequisites: JDK 22+, MySQL 8 with a database named `dsa_revision`, and optionally a [Gemini API key](https://aistudio.google.com/apikey).

```bash
export DB_PASSWORD=your_password
export GEMINI_API_KEY=your_key
./mvnw spring-boot:run
```

### Configuration

All settings come from environment variables. See [`.env.example`](.env.example).

| Variable | Default | Description |
|---|---|---|
| `DB_URL` | `jdbc:mysql://localhost:3306/dsa_revision` | JDBC URL |
| `DB_USERNAME` | `root` | Database user |
| `DB_PASSWORD` | empty | Database password |
| `GEMINI_API_KEY` | empty | Gemini API key; without it the app uses tag retrieval and reference hints |
| `PORT` | `8080` | HTTP port (set automatically by most hosts) |
| `SHOW_SQL` | `false` | Log SQL statements |
| `DEMO_MODE` | `false` | Seed sample problems on an empty database and mark all problems due on each start |

## Deploying (Render + Aiven MySQL, free)

The repo includes a Render Blueprint ([`render.yaml`](render.yaml)) that builds the Dockerfile and redeploys on every push to `main`.

1. Create a free MySQL service on [Aiven](https://aiven.io) and note its host, port, user and password.
2. In [Render](https://render.com): **New → Blueprint**, pick this repository.
3. Fill in the secrets: `DB_URL` = `jdbc:mysql://<host>:<port>/defaultdb?sslMode=REQUIRED`, `DB_USERNAME`, `DB_PASSWORD`, and optionally `GEMINI_API_KEY`.

The deployment runs in demo mode: it has no user accounts, so all visitors share one set of sample problems. The free instance sleeps after 15 minutes idle, so the first request can take about a minute.

## Tests

```bash
./mvnw verify
```

Runs unit tests, the tag-retrieval eval, and a full-app test against a throwaway MySQL started by Testcontainers (skipped if Docker isn't running). Tests that call Gemini run only when `GEMINI_API_KEY` is set; see [docs/EVALS.md](docs/EVALS.md). CI runs the same command on every push and builds the Docker image.

## Roadmap

- [x] Evaluation harness for retrieval and hint quality (Hit@3, MRR, LLM-as-judge)
- [x] Embedding-based retrieval with combined semantic and tag ranking
- [x] Hints in stages, with caching and a fallback
- [x] Docker Compose and CI
- [ ] Public deployment (Render config ready)
- [ ] User accounts (Sign in with Google/GitHub) and per-user data
- [ ] SM-2 scheduling with graded reviews and review history
