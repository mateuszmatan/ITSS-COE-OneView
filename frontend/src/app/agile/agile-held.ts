import { Signal, linkedSignal } from '@angular/core';

interface Kept<T> {
  key: string;
  value: T | undefined;
}

export function held<T>(key: () => string, value: () => T | undefined): Signal<T | undefined> {
  return linkedSignal<Kept<T>, T | undefined>({
    source: () => ({ key: key(), value: value() }),
    computation: (next, previous) =>
      next.value ?? (previous?.source.key === next.key ? previous.value : undefined),
  }).asReadonly();
}
