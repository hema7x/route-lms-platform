import { ago, inputDay, num, plural, size, price } from './format';

describe('format', () => {
  it('counts words', () => {
    expect(plural(1, 'lesson')).toBe('1 lesson');
    expect(plural(3, 'lesson')).toBe('3 lessons');
  });

  it('says how long ago something happened', () => {
    const minutes = (n: number) => Date.now() - n * 60_000;
    expect(ago(minutes(0))).toBe('Just now');
    expect(ago(minutes(5))).toBe('5 min ago');
    expect(ago(minutes(120))).toBe('2 hours ago');
    expect(ago(minutes(1440))).toBe('1 day ago');
  });

  it('writes prices', () => {
    expect(price(0)).toBe('Free');
    expect(price(1200)).toBe('1,200 EGP');
    expect(price(99.5)).toBe('99.5 EGP');
  });

  it('writes numbers and sizes', () => {
    expect(num(83.333)).toBe('83.33');
    expect(size(2048)).toBe('2 KB');
    expect(size(5 * 1048576)).toBe('5.0 MB');
    expect(inputDay(0)).toMatch(/^\d{4}-\d{2}-\d{2}$/);
  });
});
