import React, { useEffect, useMemo, useState } from 'react';
import { createRoot } from 'react-dom/client';
import { Filter, Search, Sparkles, Upload } from 'lucide-react';
import './styles.css';

const filterFields = ['garmentType', 'style', 'material', 'colorPalette', 'pattern', 'occasion', 'consumerProfile', 'continent', 'country', 'city', 'year', 'month', 'season', 'designer'];

function label(field) {
  return field.replace(/([A-Z])/g, ' $1').replace(/^./, c => c.toUpperCase());
}

function App() {
  const [images, setImages] = useState([]);
  const [filters, setFilters] = useState({});
  const [query, setQuery] = useState({ search: '' });
  const [uploading, setUploading] = useState(false);
  const [form, setForm] = useState({ designer: 'Alison', capturedAt: '2026-05-31', continent: 'Europe', country: 'France', city: 'Paris' });

  async function refresh(nextQuery = query) {
    const params = new URLSearchParams(Object.entries(nextQuery).filter(([, v]) => v));
    const [imageRes, filterRes] = await Promise.all([
      fetch(`/api/images?${params}`),
      fetch('/api/filters')
    ]);
    setImages(await imageRes.json());
    setFilters(await filterRes.json());
  }

  useEffect(() => { refresh(); }, []);

  async function uploadImage(event) {
    event.preventDefault();
    const file = event.currentTarget.file.files[0];
    if (!file) return;
    setUploading(true);
    const body = new FormData();
    body.append('file', file);
    Object.entries(form).forEach(([key, value]) => body.append(key, value));
    await fetch('/api/images', { method: 'POST', body });
    event.currentTarget.reset();
    setUploading(false);
    await refresh();
  }

  function setFilter(field, value) {
    const next = { ...query, [field]: value };
    setQuery(next);
    refresh(next);
  }

  const activeCount = useMemo(() => Object.values(query).filter(Boolean).length, [query]);

  return (
    <main>
      <header className="topbar">
        <div>
          <p className="eyebrow">Designer inspiration intelligence</p>
          <h1>Fashion Image Library</h1>
        </div>
        <div className="stat"><Sparkles size={18} /> {images.length} matches</div>
      </header>

      <section className="workspace">
        <aside className="panel upload-panel">
          <h2><Upload size={18} /> Upload</h2>
          <form onSubmit={uploadImage}>
            <input name="file" type="file" accept="image/*" />
            <input placeholder="Designer" value={form.designer} onChange={e => setForm({ ...form, designer: e.target.value })} />
            <input type="date" value={form.capturedAt} onChange={e => setForm({ ...form, capturedAt: e.target.value })} />
            <div className="triple">
              <input placeholder="Continent" value={form.continent} onChange={e => setForm({ ...form, continent: e.target.value })} />
              <input placeholder="Country" value={form.country} onChange={e => setForm({ ...form, country: e.target.value })} />
              <input placeholder="City" value={form.city} onChange={e => setForm({ ...form, city: e.target.value })} />
            </div>
            <button disabled={uploading}>{uploading ? 'Classifying...' : 'Upload + classify'}</button>
          </form>

          <h2><Filter size={18} /> Filters</h2>
          <div className="filters">
            {filterFields.map(field => (
              <label key={field}>
                <span>{label(field)}</span>
                <select value={query[field] || ''} onChange={e => setFilter(field, e.target.value)}>
                  <option value="">Any</option>
                  {(filters[field] || []).map(value => <option key={value}>{value}</option>)}
                </select>
              </label>
            ))}
          </div>
        </aside>

        <section className="library">
          <div className="searchbar">
            <Search size={19} />
            <input value={query.search || ''} placeholder="Search descriptions, metadata, notes, or tags" onChange={e => setFilter('search', e.target.value)} />
            <button onClick={() => { setQuery({ search: '' }); refresh({ search: '' }); }}>Clear {activeCount ? `(${activeCount})` : ''}</button>
          </div>

          <div className="grid">
            {images.map(image => <ImageCard key={image.id} image={image} onSaved={() => refresh()} />)}
          </div>
        </section>
      </section>
    </main>
  );
}

function ImageCard({ image, onSaved }) {
  const [notes, setNotes] = useState(image.annotation?.notes || '');
  const [tags, setTags] = useState(image.annotation?.tags || '');
  const [observations, setObservations] = useState(image.annotation?.observations || '');

  async function save() {
    await fetch(`/api/images/${image.id}/annotations`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ tags, notes, observations })
    });
    onSaved();
  }

  return (
    <article className="card">
      <img src={image.imageUrl} alt={image.description} />
      <div className="card-body">
        <div className="meta-row">
          <strong>{image.attributes.garmentType}</strong>
          <span>{image.attributes.city}, {image.attributes.country}</span>
        </div>
        <p>{image.description}</p>
        <div className="chips">
          {['style', 'material', 'pattern', 'season', 'occasion'].map(k => <span key={k}>{image.attributes[k]}</span>)}
        </div>
        <details>
          <summary>AI metadata</summary>
          <dl>{Object.entries(image.attributes).map(([k, v]) => <React.Fragment key={k}><dt>{label(k)}</dt><dd>{v}</dd></React.Fragment>)}</dl>
        </details>
        <div className="annotation">
          <strong>Designer annotation</strong>
          <input placeholder="Tags, comma separated" value={tags} onChange={e => setTags(e.target.value)} />
          <textarea placeholder="Notes" value={notes} onChange={e => setNotes(e.target.value)} />
          <textarea placeholder="Observations" value={observations} onChange={e => setObservations(e.target.value)} />
          <button onClick={save}>Save annotation</button>
        </div>
      </div>
    </article>
  );
}

createRoot(document.getElementById('root')).render(<App />);
