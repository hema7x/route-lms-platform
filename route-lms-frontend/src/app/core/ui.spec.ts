import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { Form, Ui, badPassword, badPhone, mobile } from './ui';

const event = () => new Event('submit', { cancelable: true });

describe('Form', () => {
  const form = () => TestBed.runInInjectionContext(() => new Form({ title: '' }));

  it('does not send while a rule fails', async () => {
    const f = form();
    const send = vi.fn();
    await f.submit(event(), (v) => ({ title: !v.title && 'Give it a title' }), send);
    expect(send).not.toHaveBeenCalled();
    expect(f.errors()).toEqual({ title: 'Give it a title' });
  });

  it('shows the field errors of the server next to the fields', async () => {
    const f = form();
    const error = new HttpErrorResponse({
      status: 400,
      error: { code: 'VALIDATION_FAILED', message: 'Invalid', fieldErrors: [{ field: 'title', message: 'must not be blank' }] },
    });
    await f.submit(event(), () => ({}), () => Promise.reject(error));
    expect(f.errors()).toEqual({ title: 'Must not be blank' });
    expect(f.busy()).toBe(false);
  });

  it('shows any other error as a message', async () => {
    const f = form();
    const error = new HttpErrorResponse({ status: 409, error: { code: 'X', message: 'The group is full' } });
    await f.submit(event(), () => ({}), () => Promise.reject(error));
    expect(TestBed.inject(Ui).toast()).toEqual({ text: 'The group is full', bad: true });
  });
});

describe('rules', () => {
  it('checks passwords and phones', () => {
    expect(badPassword('short1')).toBeTruthy();
    expect(badPassword('longenough')).toBeTruthy();
    expect(badPassword('longenough1')).toBe(false);
    expect(badPhone('')).toBe(false);
    expect(badPhone('01012345678')).toBe(false);
    for (const phone of ['+201096896712', '00201096896712', '201096896712', '+20 109 689 6712', '+2001096896712']) {
      expect(badPhone(phone)).toBe(false);
      expect(mobile(phone)).toBe('01096896712');
    }
    expect(badPhone('0212345678')).toBeTruthy();
    expect(badPhone('+201396896712')).toBeTruthy();
    expect(badPhone('+966512345678')).toBeTruthy();
  });
});
