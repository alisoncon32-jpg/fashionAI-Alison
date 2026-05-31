# Fashion Garment Classification & Inspiration Web App

A lightweight Java + React proof of concept for organizing fashion inspiration photos. Designers can upload images, receive AI-like garment metadata, search/filter the visual library, and add their own searchable annotations.

## Stack

- Backend: Java 24, built-in `HttpServer`, no Maven/Gradle required
- Frontend: React + Vite source in `app/frontend`
- Storage: local filesystem JSON/image files under `app/backend/data`
- Tests: Java assertion-based unit/integration tests and a Node end-to-end smoke test

The classifier is deterministic for local review: it produces rich descriptions and structured fields from upload context, filename hints, and image color analysis. `app/backend/src/main/java/com/fashion/classifier/GarmentClassifier.java` is the integration point for replacing this with OpenAI, Gemini, Claude, or another multimodal model.

## Repository Structure

```text
/app
  /backend   Java API server and classifier
  /frontend  React UI
/eval        Evaluation fixture and script
/tests       Unit, integration, and end-to-end tests
README.md
```

## Run Locally

Start the Java API:

```bash
cd app/backend
./run.sh
```

The API runs at `http://localhost:8080`.

For the React UI:

```bash
cd app/frontend
npm install
npm run dev
```

Open `http://localhost:5173`. The Vite dev server proxies `/api` to the Java backend.

If you prefer not to install frontend packages, the backend also serves the checked-in static fallback at `http://localhost:8080`.

## Core Workflow

1. Upload a garment image with optional designer, date, and location context.
2. The Java classifier returns a natural-language description and structured metadata: garment type, style, material, color palette, pattern, season, occasion, consumer profile, trend notes, and location context.
3. The image library renders as a visual grid.
4. Filters are generated dynamically from the stored data, including fashion and contextual fields.
5. Full-text search covers AI descriptions, metadata, and designer annotations.
6. Designers can add tags, notes, and observations that remain distinct from AI-generated metadata.

## Tests

From the repository root:

```bash
./tests/run_all.sh
```

Included coverage:

- Unit: model output parsing into structured attributes
- Integration: filtering by location, time, and fashion fields
- End-to-end: start server, upload/classify an image, annotate it, then filter/search it

## Evaluation Summary

Run:

```bash
node eval/evaluate_model.mjs
```

The included fixture simulates a 60-image labeled evaluation set across garment type, style, material, occasion, and location context. In a production evaluation, replace `eval/labeled_set.json` with 50-100 real open-source garment/street-fashion images and manually labeled expected attributes.

Current local fixture results are intentionally transparent: the deterministic classifier performs best when useful context is supplied in filename/location fields, and struggles on material/pattern nuance that normally requires a true vision-language model.

## Product Trade-offs

- No API key is required, so reviewers can run the workflow immediately.
- The classifier is structured like a multimodal response parser, but image understanding is intentionally approximate.
- Local JSON persistence keeps setup simple; a team deployment should use Postgres/S3 or similar.
- The UI favors fast upload, dynamic filtering, and annotation clarity over account management or collaboration features.

## Next Improvements

- Swap the deterministic classifier with a multimodal model and keep the same `ClassificationResult` contract.
- Add authenticated designer profiles and shared team libraries.
- Store vector embeddings for semantic image/text search.
- Expand evaluation with real labeled images from Pexels, DeepFashion, Fashionpedia, or a team-owned image library.
