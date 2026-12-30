import { HttpClient, HttpErrorResponse, HttpEventType, httpResource } from '@angular/common/http';
import { Injectable, Signal, computed, inject } from '@angular/core';
import { firstValueFrom, lastValueFrom, tap } from 'rxjs';
import { FieldError, StoredFile } from './models';

export const API = '/api/v1';

export interface Problem {
  status: number;
  code: string;
  message: string;
  fields: FieldError[];
}

export function problem(error: unknown): Problem {
  if (error instanceof HttpErrorResponse) {
    const body = typeof error.error === 'object' ? error.error : null;
    return {
      status: error.status,
      code: body?.code ?? '',
      message: body?.message ?? 'The site cannot reach the server. Try again in a moment.',
      fields: body?.fieldErrors ?? [],
    };
  }
  return { status: 0, code: '', message: 'Something went wrong. Try again.', fields: [] };
}

export interface Load<T> {
  data: Signal<T | undefined>;
  problem: Signal<Problem | undefined>;
  reload: () => void;
  set: (value: T) => void;
}

export function load<T>(path: () => string | undefined): Load<T> {
  const resource = httpResource<T>(() => {
    const url = path();
    return url ? API + url : undefined;
  });
  return {
    data: computed(() => (resource.hasValue() ? (resource.value() as T) : undefined)),
    problem: computed(() => (resource.status() === 'error' ? problem(resource.error()) : undefined)),
    reload: () => resource.reload(),
    set: (value) => resource.set(value),
  };
}

@Injectable({ providedIn: 'root' })
export class Api {
  private readonly http = inject(HttpClient);

  get<T>(path: string): Promise<T> {
    return firstValueFrom(this.http.get<T>(API + path));
  }

  post<T = void>(path: string, body: unknown = null): Promise<T> {
    return firstValueFrom(this.http.post<T>(API + path, body));
  }

  put<T = void>(path: string, body: unknown = null): Promise<T> {
    return firstValueFrom(this.http.put<T>(API + path, body));
  }

  patch<T = void>(path: string, body: unknown = null): Promise<T> {
    return firstValueFrom(this.http.patch<T>(API + path, body));
  }

  delete<T = void>(path: string): Promise<T> {
    return firstValueFrom(this.http.delete<T>(API + path));
  }

  async upload(file: File, progress?: (percent: number) => void): Promise<StoredFile> {
    const body = new FormData();
    body.append('file', file);
    const last = await lastValueFrom(
      this.http
        .post<StoredFile>(API + '/files', body, { reportProgress: true, observe: 'events' })
        .pipe(
          tap((event) => {
            if (event.type === HttpEventType.UploadProgress && event.total) {
              progress?.(Math.round((event.loaded / event.total) * 100));
            }
          }),
        ),
    );
    return (last as unknown as { body: StoredFile }).body;
  }
}
