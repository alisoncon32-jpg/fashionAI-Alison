# Fashion Garment Classification & Inspiration Web App

A lightweight Java + React proof of concept for organizing fashion inspiration photos. Designers can upload images, receive multimodal AI garment metadata, search/filter the visual library, and add their own searchable annotations.

## Stack

- Backend: Java 24, built-in `HttpServer`, no Maven/Gradle required
- Frontend: React + Vite source in `app/frontend`
- AI: OpenAI Responses API vision model when `OPENAI_API_KEY` is configured; local heuristic fallback otherwise
- Storage: local filesystem image files under `app/backend/data/uploads`; in-memory metadata for the POC
- Tests: Java assertion-based unit/integration tests and a Node end-to-end smoke test

`app/backend/src/main/java/com/fashion/classifier/OpenAIVisionClassifier.java` sends each uploaded image to a multimodal model and asks for a rich description plus structured fashion attributes. `GarmentClassifier.java` keeps a local fallback so the app still runs without credentials, but the fallback is not a substitute for real model quality.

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
export OPENAI_API_KEY=your_api_key_here
# optional: export OPENAI_MODEL=gpt-4.1
./run.sh
```

The API runs at `http://localhost:8080`.

If `OPENAI_API_KEY` is not set, uploads still work, but classification uses a local heuristic fallback and will be less accurate.

For the React UI:

```bash
cd app/frontend
npm install
npm run dev
```

Open `http://localhost:5173`. The Vite dev server proxies `/api` to the Java backend.

If you prefer not to install frontend packages, the backend also serves the checked-in static fallback at `http://localhost:8080`.

## API Configuration

The app uses the OpenAI Responses API for multimodal garment classification.

Required for real AI classification:

```bash
export OPENAI_API_KEY=your_api_key_here
```

Optional model override:

```bash
export OPENAI_MODEL=gpt-4.1
```

Recommended local startup:

```bash
cd app/backend
export OPENAI_API_KEY=your_api_key_here
export OPENAI_MODEL=gpt-4.1
./run.sh
```

Then start the React app in another terminal:

```bash
cd app/frontend
npm install
npm run dev
```

Important notes:

- Do not commit API keys to git.
- Keep secrets in environment variables, a local shell profile, or your deployment secret manager.
- If `OPENAI_API_KEY` is missing or the API call fails, the backend falls back to a local heuristic classifier so the app remains usable for demos.
- The fallback is less accurate and should not be used for model-quality evaluation.
- The backend currently sends the uploaded image as a base64 image input to the OpenAI Responses API and asks for a JSON object containing the rich description and structured fashion attributes.

Relevant implementation files:

```text
app/backend/src/main/java/com/fashion/classifier/OpenAIVisionClassifier.java
app/backend/src/main/java/com/fashion/classifier/GarmentClassifier.java
```

## Core Workflow

1. Upload a garment image with optional designer, date, and location context.
2. The backend sends the image to a multimodal AI model and returns a natural-language description plus structured metadata: garment type, style, material, color palette, pattern, season, occasion, consumer profile, cultural influence, trend notes, and location context.
3. The image library renders as a visual grid.
4. Filters are generated dynamically from the stored data, including fashion and contextual fields.
5. Full-text search covers AI descriptions, metadata, and designer annotations.
6. Designers can add tags, notes, and observations that remain distinct from AI-generated metadata.

## Search + Filtering

The search and filtering workflow is implemented end to end in the Java API and React UI.

- Visual grid: uploaded images render as responsive cards in the design library.
- Full-text search: the search box calls `GET /api/images?search=<query>` and matches image descriptions, AI metadata, file names, designer names, tags, notes, and observations. Natural queries such as `embroidered neckline` or `artisan market` are supported through substring matching across the combined searchable text.
- Dynamic filters: the frontend calls `GET /api/filters`; the backend generates filter options from the current uploaded records rather than hardcoding values in the UI.
- Garment filters: `garmentType`, `style`, `material`, `colorPalette`, `pattern`, `occasion`, `consumerProfile`, and `trendNotes`.
- Context filters: `continent`, `country`, `city`, `year`, `month`, `season`, and `designer`.
- Combined filtering: search and filters can be used together, for example `search=embroidered&country=India&occasion=Cultural ceremony / formal event`.

Current API endpoints:

```text
GET  /api/images
GET  /api/images?search=embroidered%20neckline
GET  /api/images?garmentType=Dress&season=Spring
GET  /api/filters
POST /api/images
POST /api/images/{id}/annotations
```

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

Current local fixture results are intentionally transparent: the fallback classifier performs best when useful context is supplied in filename/location fields, and struggles on material/pattern nuance. Real project evaluation should be run with `OPENAI_API_KEY` enabled so the multimodal model is evaluated, not the fallback.

## Product Trade-offs

- The app can run without an API key, but accurate classification requires a multimodal model.
- The fallback exists for local demo resilience only; it should not be presented as production AI quality.
- Local JSON persistence keeps setup simple; a team deployment should use Postgres/S3 or similar.
- The UI favors fast upload, dynamic filtering, and annotation clarity over account management or collaboration features.

## Next Improvements

- Persist metadata in a real database so AI results survive backend restarts.
- Add authenticated designer profiles and shared team libraries.
- Store vector embeddings for semantic image/text search.
- Expand evaluation with real labeled images from Pexels, DeepFashion, Fashionpedia, or a team-owned image library.
