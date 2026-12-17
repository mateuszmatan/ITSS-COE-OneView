import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { held } from './agile-held';

describe('held', () => {
  it('keeps the last value while the next one for the same key is on its way', () => {
    TestBed.runInInjectionContext(() => {
      const key = signal('department 3');
      const value = signal<string | undefined>(undefined);
      const kept = held(key, value);

      expect(kept()).toBeUndefined();

      value.set('first answer');
      expect(kept()).toBe('first answer');

      value.set(undefined);
      expect(kept()).toBe('first answer');

      value.set('second answer');
      expect(kept()).toBe('second answer');
    });
  });

  it('drops the value when the key changes, so that one record never stands in for another', () => {
    TestBed.runInInjectionContext(() => {
      const key = signal('department 3');
      const value = signal<string | undefined>('answer for 3');
      const kept = held(key, value);

      expect(kept()).toBe('answer for 3');

      key.set('department 5');
      value.set(undefined);
      expect(kept()).toBeUndefined();

      value.set('answer for 5');
      expect(kept()).toBe('answer for 5');
    });
  });
});
