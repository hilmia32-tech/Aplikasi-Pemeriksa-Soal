/**
 * @license
 * SPDX-License-Identifier: Apache-2.0
 */

import { useEffect, useState } from 'react';
import { ExternalLink, Loader2, RotateCw } from 'lucide-react';

const PORTAL_URL =
  'https://script.google.com/macros/s/AKfycbxFwZc1ItrgngGXEfO_xU8OMCilG5DqMMo3RehJCok29OY2-JXoQV56-0hXjJUAzeQ/exec';

export default function App() {
  const [isLoading, setIsLoading] = useState(true);
  const [showSlowFallback, setShowSlowFallback] = useState(false);
  const [hasError, setHasError] = useState(false);
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    if (!isLoading) {
      setShowSlowFallback(false);
      return;
    }

    const timer = window.setTimeout(() => {
      setShowSlowFallback(true);
    }, 6000);

    return () => window.clearTimeout(timer);
  }, [isLoading, reloadKey]);

  const handleReload = () => {
    setIsLoading(true);
    setHasError(false);
    setShowSlowFallback(false);
    setReloadKey((prev) => prev + 1);
  };

  return (
    <main className="relative h-dvh w-screen overflow-hidden bg-slate-50">
      <iframe
        key={reloadKey}
        src={PORTAL_URL}
        title="Portal Web Aplikasi Koreksi Otomatis AI"
        onLoad={() => {
          setIsLoading(false);
          setHasError(false);
        }}
        onError={() => {
          setIsLoading(false);
          setHasError(true);
        }}
        allow="camera; microphone; clipboard-read; clipboard-write; fullscreen"
        className="block h-full w-full border-0 bg-white"
      />

      {(isLoading || hasError) && (
        <div
          role="status"
          aria-live="polite"
          className="absolute inset-0 z-10 flex flex-col items-center justify-center bg-slate-50 px-6 text-center"
        >
          <div className="max-w-md space-y-5">
            {!hasError ? (
              <div className="mx-auto flex h-11 w-11 items-center justify-center rounded-xl border border-slate-200 bg-white text-slate-700 shadow-xs">
                <Loader2 className="h-5 w-5 animate-spin" aria-hidden="true" />
              </div>
            ) : null}

            <div className="space-y-1.5">
              <h1 className="text-lg font-semibold tracking-tight text-slate-900">
                {hasError ? 'Portal tidak dapat dimuat di frame ini' : 'Memuat Portal Web'}
              </h1>
              <p className="text-sm leading-relaxed text-slate-600">
                {hasError
                  ? 'Peramban membatasi tampilan langsung. Anda dapat memuat ulang atau membuka portal langsung di tab baru.'
                  : 'Menghubungkan langsung ke Aplikasi Koreksi Otomatis AI.'}
              </p>
            </div>

            {(showSlowFallback || hasError) && (
              <div className="flex flex-wrap items-center justify-center gap-3 pt-1">
                <button
                  type="button"
                  onClick={handleReload}
                  className="inline-flex min-h-[40px] items-center gap-2 whitespace-nowrap rounded-lg border border-slate-200 bg-white px-4 py-2 text-sm font-medium text-slate-800 transition-colors hover:bg-slate-100 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-slate-900"
                >
                  <RotateCw className="h-4 w-4" aria-hidden="true" />
                  <span>Muat Ulang</span>
                </button>
                <a
                  href={PORTAL_URL}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="inline-flex min-h-[40px] items-center gap-2 whitespace-nowrap rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white transition-colors hover:bg-slate-800 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-slate-900"
                >
                  <span>Buka Portal Langsung</span>
                  <ExternalLink className="h-4 w-4" aria-hidden="true" />
                </a>
              </div>
            )}
          </div>
        </div>
      )}
    </main>
  );
}
