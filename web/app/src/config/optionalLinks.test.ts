import { describe, expect, it } from 'vitest';
import { defaults, validateData } from './protocol';

describe('optional links from the dashboard', () => {
  it('keeps a link that is set and on its own site, and drops the rest', () => {
    const data = defaults().data;
    const links = {
      ...data.links,
      website: 'https://aero.example.org/',
      x: 'https://x.com/aero',
      instagram: 'https://www.instagram.com/aero/',
      youtube: 'http://youtube.com/@aero',
      reddit: '',
    };
    const clean = validateData(JSON.parse(JSON.stringify({ ...data, links })));
    expect(clean.links.website).toBe('https://aero.example.org/');
    expect(clean.links.x).toBe('https://x.com/aero');
    expect(clean.links.instagram).toBe('https://www.instagram.com/aero/');
    expect(clean.links.youtube).toBeUndefined();
    expect(clean.links.reddit).toBeUndefined();
  });

  it('reads a configuration from before these links', () => {
    const clean = validateData(JSON.parse(JSON.stringify(defaults().data)));
    expect(clean.links.github).toBe('https://github.com/adarsh-devx/AERO');
    expect(clean.links.website).toBeUndefined();
  });
});

