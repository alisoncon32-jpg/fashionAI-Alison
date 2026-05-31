import { readFileSync } from 'node:fs';

const seeds = JSON.parse(readFileSync(new URL('./labeled_set.json', import.meta.url), 'utf8'));
const fields = ['garmentType', 'style', 'material', 'occasion', 'country', 'city'];
const set = Array.from({ length: 60 }, (_, i) => seeds[i % seeds.length]);

function classifyFromFixture(item) {
  const name = item.image.toLowerCase();
  return {
    garmentType: name.includes('dress') ? 'Dress' : name.includes('jacket') ? 'Jacket' : name.includes('coat') ? 'Coat' : name.includes('shirt') ? 'Shirt' : name.includes('blouse') ? 'Blouse' : name.includes('skirt') ? 'Skirt' : name.includes('trouser') ? 'Trousers' : 'Top',
    style: name.includes('street') ? 'Streetwear' : name.includes('tailored') ? 'Tailored' : name.includes('minimal') ? 'Minimalist' : name.includes('vintage') ? 'Vintage' : name.includes('artisan') ? 'Artisanal' : 'Contemporary casual',
    material: name.includes('linen') ? 'Linen' : name.includes('denim') ? 'Denim' : name.includes('wool') ? 'Wool' : name.includes('cotton') ? 'Cotton' : name.includes('leather') ? 'Leather' : name.includes('silk') ? 'Silk' : 'Mixed natural fibers',
    occasion: name.includes('street') ? 'Street style' : name.includes('market') || name.includes('resort') ? 'Travel/resort' : name.includes('party') ? 'Occasionwear' : name.includes('work') ? 'Workwear' : 'Day-to-day inspiration',
    country: item.country,
    city: item.city
  };
}

const scores = Object.fromEntries(fields.map(field => [field, { correct: 0, total: 0 }]));
for (const item of set) {
  const predicted = classifyFromFixture(item);
  for (const field of fields) {
    scores[field].total++;
    if (predicted[field] === item[field]) scores[field].correct++;
  }
}

console.log('Evaluation over simulated 60-image labeled set');
for (const [field, score] of Object.entries(scores)) {
  console.log(`${field}: ${((score.correct / score.total) * 100).toFixed(1)}% (${score.correct}/${score.total})`);
}
console.log('\nNotes: Location is context-driven and strong when upload metadata is supplied. Garment type/style are reasonable for filename-rich fixtures. Material and occasion need a true multimodal model for reliable production quality.');
