import { Pipe, PipeTransform } from '@angular/core';

type When = string | number | Date;

export const day = (when: When) =>
  new Date(when).toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' });
export const clock = (when: When) =>
  new Date(when).toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit' });
export const moment = (when: When) => `${day(when)}, ${clock(when)}`;
export const plural = (count: number, word: string) => `${count} ${word}${count === 1 ? '' : 's'}`;
export const num = (value: number) => String(Math.round(value * 100) / 100);
export const price = (value: number) => (value > 0 ? `${value.toLocaleString('en-US', { maximumFractionDigits: 2 })} EGP` : 'Free');
export const past = (when: When) => new Date(when).getTime() < Date.now();
export const firstName = (name: string) => name.split(' ')[0];

export function ago(when: When): string {
  const minutes = Math.max(0, Math.round((Date.now() - new Date(when).getTime()) / 60_000));
  if (minutes < 1) return 'Just now';
  if (minutes < 60) return `${minutes} min ago`;
  if (minutes < 1440) return `${plural(Math.round(minutes / 60), 'hour')} ago`;
  return minutes < 14400 ? `${plural(Math.round(minutes / 1440), 'day')} ago` : day(when);
}

export const size = (bytes: number) =>
  bytes > 1e6 ? `${(bytes / 1048576).toFixed(1)} MB` : `${Math.max(1, Math.round(bytes / 1024))} KB`;

const two = (value: number) => String(value).padStart(2, '0');

export function inputDay(daysAhead: number): string {
  const date = new Date();
  date.setDate(date.getDate() + daysAhead);
  return `${date.getFullYear()}-${two(date.getMonth() + 1)}-${two(date.getDate())}`;
}

@Pipe({ name: 'day' })
export class DayPipe implements PipeTransform {
  transform = day;
}

@Pipe({ name: 'clock' })
export class ClockPipe implements PipeTransform {
  transform = clock;
}

@Pipe({ name: 'moment' })
export class MomentPipe implements PipeTransform {
  transform = moment;
}

@Pipe({ name: 'ago' })
export class AgoPipe implements PipeTransform {
  transform = ago;
}

@Pipe({ name: 'plural' })
export class PluralPipe implements PipeTransform {
  transform = plural;
}

@Pipe({ name: 'num' })
export class NumPipe implements PipeTransform {
  transform = num;
}

@Pipe({ name: 'price' })
export class PricePipe implements PipeTransform {
  transform = price;
}

@Pipe({ name: 'size' })
export class SizePipe implements PipeTransform {
  transform = size;
}

@Pipe({ name: 'first' })
export class FirstPipe implements PipeTransform {
  transform = firstName;
}
