import { describe, expect, it } from 'vitest';
import { RecipeLimits } from './models';
import { parseDurationMinutes, parsePastedRecipe } from './paste';

describe('parseDurationMinutes', () => {
  it('parses ISO-8601 and readable durations', () => {
    expect(parseDurationMinutes('PT25M')).toBe(25);
    expect(parseDurationMinutes('PT1H20M')).toBe(80);
    expect(parseDurationMinutes('P1DT2H')).toBe(1560);
    expect(parseDurationMinutes('PT90S')).toBe(2);
    expect(parseDurationMinutes('1 hr 15 mins')).toBe(75);
    expect(parseDurationMinutes('1.5 hours')).toBe(90);
    expect(parseDurationMinutes('45m')).toBe(45);
    expect(parseDurationMinutes('30')).toBe(30);
    expect(parseDurationMinutes(40)).toBe(40);
    expect(parseDurationMinutes('PT0M')).toBeNull();
    expect(parseDurationMinutes('soon')).toBeNull();
    expect(parseDurationMinutes(null)).toBeNull();
  });
});

describe('parsePastedRecipe', () => {
  it('returns null for blank input', () => {
    expect(parsePastedRecipe('   \n\t ')).toBeNull();
  });

  it('parses raw schema.org Recipe JSON-LD with HowToSection and ISO durations', () => {
    const ld = JSON.stringify({
      '@context': 'https://schema.org',
      '@type': 'Recipe',
      name: 'Garlic Butter Salmon',
      url: 'https://Example.com/recipes/salmon/?utm_source=ig#print',
      author: { '@type': 'Person', name: 'Chef Ada' },
      image: [{ '@type': 'ImageObject', url: 'https://example.com/salmon.jpg' }],
      description: 'Crisp pan-seared salmon.',
      recipeYield: ['4 servings', '4'],
      prepTime: 'PT10M',
      cookTime: 'PT15M',
      recipeCategory: 'Dinner',
      recipeCuisine: 'American',
      keywords: 'quick, seafood, Dinner',
      recipeIngredient: ['4 salmon fillets', '2 tbsp butter', '3 cloves garlic, minced'],
      recipeInstructions: [
        {
          '@type': 'HowToSection',
          name: 'Sear',
          itemListElement: [
            { '@type': 'HowToStep', text: '1. Pat salmon dry and season.' },
            { '@type': 'HowToStep', text: 'Sear 4 minutes per side.' },
          ],
        },
        { '@type': 'HowToStep', text: 'Baste with garlic butter.' },
      ],
    });
    const parsed = parsePastedRecipe(ld)!;
    expect(parsed.title).toBe('Garlic Butter Salmon');
    expect(parsed.sourceUrl).toBe('https://example.com/recipes/salmon/');
    expect(parsed.sourceName).toBe('Chef Ada');
    expect(parsed.imageUrl).toBe('https://example.com/salmon.jpg');
    expect(parsed.description).toBe('Crisp pan-seared salmon.');
    expect(parsed.servings).toBe(4);
    expect(parsed.servingsText).toBe('4 servings');
    expect(parsed.prepMinutes).toBe(10);
    expect(parsed.cookMinutes).toBe(15);
    expect(parsed.totalMinutes).toBe(25);
    expect(parsed.importMethod).toBe('web');
    expect(parsed.tags).toEqual(['Dinner', 'American', 'quick', 'seafood']);
    expect(parsed.ingredients.map((i) => i.raw)).toEqual([
      '4 salmon fillets',
      '2 tbsp butter',
      '3 cloves garlic, minced',
    ]);
    expect(parsed.steps).toEqual([
      { text: 'Pat salmon dry and season.', group: 'Sear' },
      { text: 'Sear 4 minutes per side.', group: 'Sear' },
      { text: 'Baste with garlic butter.', group: null },
    ]);
  });

  it('extracts the richest Recipe node from HTML script tags and @graph', () => {
    const html = `
      <html><head>
      <script type="application/ld+json">
        {"@graph": [
          {"@type": "WebPage", "name": "Blog"},
          {"@type": ["Thing", "https://schema.org/Recipe"], "name": "Stub", "recipeIngredient": ["1 egg"]},
          {"@type": "Recipe", "name": "Full Omelette", "recipeIngredient": ["3 eggs", "1 tbsp butter"], "recipeInstructions": "Whisk eggs.\\nCook in butter."}
        ]}
      </script>
      </head></html>
    `;
    const parsed = parsePastedRecipe(html)!;
    expect(parsed.title).toBe('Full Omelette');
    expect(parsed.ingredients).toHaveLength(2);
    expect(parsed.steps.map((s) => s.text)).toEqual(['Whisk eggs.', 'Cook in butter.']);
    expect(parsed.importMethod).toBe('manual');
  });

  it('parses structured plain-text recipes with metadata, sections, bullets and numbered steps', () => {
    const text = `
      # Lemon Pasta
      Source: https://kitchen.example/lemon-pasta
      Servings: 4
      Prep time: 10 mins
      Cook time: 15 mins
      Tags: Dinner, Vegetarian

      Ingredients:
      - 400 g spaghetti
      * 2 lemons, zested and juiced
      • 1/2 cup parmesan

      Directions:
      1. Boil salted water and cook spaghetti until al dente.
      2. Toss pasta with lemon zest, juice, and parmesan.

      Notes:
      Save half a cup of pasta water to loosen the sauce.
    `;
    const parsed = parsePastedRecipe(text)!;
    expect(parsed.title).toBe('Lemon Pasta');
    expect(parsed.sourceUrl).toBe('https://kitchen.example/lemon-pasta');
    expect(parsed.servings).toBe(4);
    expect(parsed.prepMinutes).toBe(10);
    expect(parsed.cookMinutes).toBe(15);
    expect(parsed.totalMinutes).toBe(25);
    expect(parsed.tags).toEqual(['Dinner', 'Vegetarian']);
    expect(parsed.ingredients.map((i) => i.raw)).toEqual([
      '400 g spaghetti',
      '2 lemons, zested and juiced',
      '1/2 cup parmesan',
    ]);
    expect(parsed.steps.map((s) => s.text)).toEqual([
      'Boil salted water and cook spaghetti until al dente.',
      'Toss pasta with lemon zest, juice, and parmesan.',
    ]);
    expect(parsed.notes).toBe('Save half a cup of pasta water to loosen the sauce.');
  });

  it('classifies sectionless pasted recipes best-effort', () => {
    const text = `
      Quick Guacamole
      - 2 ripe avocados
      1 lime, juiced
      Salt to taste
      1. Mash avocados with lime juice and salt.
      Serve immediately with tortilla chips.
    `;
    const parsed = parsePastedRecipe(text)!;
    expect(parsed.title).toBe('Quick Guacamole');
    expect(parsed.ingredients.map((i) => i.raw)).toEqual(['2 ripe avocados', '1 lime, juiced', 'Salt to taste']);
    expect(parsed.steps.map((s) => s.text)).toEqual([
      'Mash avocados with lime juice and salt.',
      'Serve immediately with tortilla chips.',
    ]);
  });

  it('enforces RecipeLimits on pasted JSON-LD', () => {
    const ld = JSON.stringify({
      '@type': 'Recipe',
      name: 'X'.repeat(300),
      recipeIngredient: Array.from({ length: 120 }, (_, i) => `${i + 1} g flour`),
      recipeInstructions: Array.from({ length: 120 }, (_, i) => `Step ${i + 1}`),
    });
    const parsed = parsePastedRecipe(ld)!;
    expect(parsed.title.length).toBeLessThanOrEqual(RecipeLimits.TITLE);
    expect(parsed.ingredients).toHaveLength(RecipeLimits.MAX_INGREDIENTS);
    expect(parsed.steps).toHaveLength(RecipeLimits.MAX_STEPS);
  });
});
