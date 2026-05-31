import React, { useEffect, useMemo, useRef, useState } from 'react';
import { createRoot } from 'react-dom/client';
import { HelpCircle, Image, Plus, Search, Sparkles, Upload } from 'lucide-react';
import './styles.css';

const popularTags = ['Dresses', 'Casual Wear', 'Evening Wear', 'Streetwear', 'Vintage', 'Minimalist', 'Prints & Patterns', 'Accessories'];

const categories = [
  { id: 'all', label: 'All Images' },
  { id: 'outerwear', label: 'Outerwear', types: ['Jacket', 'Coat'] },
  { id: 'dresses', label: 'Dresses', types: ['Dress'] },
  { id: 'sportswear', label: 'Sportswear', terms: ['sportswear', 'street style', 'active'] }
];

function label(field) {
  return field.replace(/([A-Z])/g, ' $1').replace(/^./, c => c.toUpperCase());
}

function App() {
  const fileInputRef = useRef(null);
  const [images, setImages] = useState([]);
  const [query, setQuery] = useState({ search: '' });
  const [selectedCategory, setSelectedCategory] = useState('all');
  const [uploading, setUploading] = useState(false);
  const [status, setStatus] = useState('');
  const [form] = useState({
    designer: 'Alison',
    capturedAt: '2026-05-31',
    continent: 'Unspecified',
    country: 'Unspecified',
    city: 'Unspecified'
  });

  async function refresh(nextQuery = query) {
    const params = new URLSearchParams(Object.entries(nextQuery).filter(([, v]) => v));
    const imageRes = await fetch(`/api/images?${params}`);
    setImages(await imageRes.json());
  }

  useEffect(() => { refresh(); }, []);

  const visibleImages = useMemo(() => {
    const category = categories.find(item => item.id === selectedCategory);
    if (!category || category.id === 'all') return images;
    return images.filter(image => categoryMatches(image, category));
  }, [images, selectedCategory]);

  const categoryCounts = useMemo(() => {
    return Object.fromEntries(categories.map(category => [
      category.id,
      category.id === 'all' ? images.length : images.filter(image => categoryMatches(image, category)).length
    ]));
  }, [images]);

  function triggerUpload() {
    fileInputRef.current?.click();
  }

  async function uploadSelectedFile(event) {
    const file = event.target.files?.[0];
    if (!file) return;
    setUploading(true);
    setStatus('Preparing image...');
    try {
      const preparedFile = await prepareImage(file);
      setStatus('Uploading and classifying...');
      const body = new FormData();
      body.append('file', preparedFile);
      Object.entries(form).forEach(([key, value]) => body.append(key, value));
      const response = await fetch('/api/images', { method: 'POST', body });
      if (!response.ok) throw new Error('Upload failed');
      const record = await response.json();
      setImages(current => [record, ...current]);
      setSelectedCategory('all');
      setStatus('Image added');
    } catch (error) {
      setStatus(error.message || 'Upload failed');
    } finally {
      setUploading(false);
      event.target.value = '';
    }
  }

  function updateSearch(value) {
    const next = { search: value };
    setQuery(next);
    refresh(next);
  }

  function applyTag(tag) {
    updateSearch(tag);
  }

  return (
    <main>
      <header className="topbar">
        <h1><Image size={24} /> Design Library</h1>
        <button className="primary-action" type="button" onClick={triggerUpload} disabled={uploading}>
          <Upload size={17} /> {uploading ? 'Uploading...' : 'Upload Image'}
        </button>
        <input ref={fileInputRef} className="hidden-file" type="file" accept="image/*" onChange={uploadSelectedFile} />
      </header>

      <section className="home-shell">
        <div className="searchbar">
          <Search size={21} />
          <input value={query.search} placeholder="Search images, categories, or tags..." onChange={event => updateSearch(event.target.value)} />
        </div>

        <section className="tag-section">
          <h2>Popular Tags</h2>
          <div className="tag-row">
            {popularTags.map(tag => (
              <button key={tag} type="button" className={query.search === tag ? 'tag active' : 'tag'} onClick={() => applyTag(tag)}>
                {tag}
              </button>
            ))}
          </div>
        </section>

        <section className="category-section">
          <div className="section-heading">
            <h2>Categories</h2>
            <button type="button" className="ghost-action"><Plus size={17} /> Create Category</button>
          </div>
          <div className="category-grid">
            {categories.map(category => (
              <button
                key={category.id}
                type="button"
                className={selectedCategory === category.id ? 'category-card active' : 'category-card'}
                onClick={() => setSelectedCategory(category.id)}
              >
                <span className="category-icon"><Image size={22} /></span>
                <strong>{category.label}</strong>
                <span>{imageCountText(categoryCounts[category.id] || 0)}</span>
              </button>
            ))}
          </div>
          <p className="ai-note"><Sparkles size={15} /> Categories are automatically organized by AI</p>
        </section>

        {status && <p className="status">{status}</p>}

        {visibleImages.length === 0 ? (
          <section className="empty-state">
            <div className="empty-icon"><Image size={34} /></div>
            <h2>No images yet</h2>
            <p>Upload your first design and let AI organize it automatically</p>
            <button className="primary-action" type="button" onClick={triggerUpload} disabled={uploading}>
              <Upload size={17} /> Upload Now
            </button>
          </section>
        ) : (
          <section className="library-grid">
            {visibleImages.map(image => <ImageCard key={image.id} image={image} onSaved={() => refresh()} />)}
          </section>
        )}
      </section>

      <button type="button" className="help-button" aria-label="Help"><HelpCircle size={21} /></button>
    </main>
  );
}

function categoryMatches(image, category) {
  const type = image.attributes.garmentType || '';
  const searchable = `${image.description} ${Object.values(image.attributes).join(' ')}`.toLowerCase();
  if (category.types?.includes(type)) return true;
  return category.terms?.some(term => searchable.includes(term)) || false;
}

function imageCountText(count) {
  return `${count} ${count === 1 ? 'image' : 'images'}`;
}

async function prepareImage(file) {
  if (!file.type.startsWith('image/') || file.size < 1_500_000) {
    return file;
  }

  const bitmap = await createImageBitmap(file);
  const maxSide = 1400;
  const ratio = Math.min(1, maxSide / Math.max(bitmap.width, bitmap.height));
  const width = Math.round(bitmap.width * ratio);
  const height = Math.round(bitmap.height * ratio);
  const canvas = document.createElement('canvas');
  canvas.width = width;
  canvas.height = height;
  canvas.getContext('2d').drawImage(bitmap, 0, 0, width, height);

  const blob = await new Promise(resolve => canvas.toBlob(resolve, 'image/jpeg', 0.82));
  if (!blob) return file;
  const baseName = file.name.replace(/\.[^.]+$/, '');
  return new File([blob], `${baseName}.jpg`, { type: 'image/jpeg' });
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
    <article className="image-card">
      <img src={image.imageUrl} alt={image.description} />
      <div className="image-card-body">
        <div className="meta-row">
          <strong>{image.attributes.garmentType}</strong>
          <span>{image.attributes.city}, {image.attributes.country}</span>
        </div>
        <p>{image.description}</p>
        <div className="chip-row">
          {['style', 'material', 'pattern', 'season', 'occasion'].map(key => <span key={key}>{image.attributes[key]}</span>)}
        </div>
        <details>
          <summary>AI metadata</summary>
          <dl>{Object.entries(image.attributes).map(([key, value]) => <React.Fragment key={key}><dt>{label(key)}</dt><dd>{value}</dd></React.Fragment>)}</dl>
        </details>
        <div className="annotation">
          <strong>Designer annotation</strong>
          <input placeholder="Tags, comma separated" value={tags} onChange={event => setTags(event.target.value)} />
          <textarea placeholder="Notes" value={notes} onChange={event => setNotes(event.target.value)} />
          <textarea placeholder="Observations" value={observations} onChange={event => setObservations(event.target.value)} />
          <button type="button" onClick={save}>Save annotation</button>
        </div>
      </div>
    </article>
  );
}

createRoot(document.getElementById('root')).render(<App />);
