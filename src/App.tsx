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
  const [showFallback, setShowFallback] = useState(false);
  const [hasError, setHasError] = useState(false);
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    if (!isLoading) {
      setShowFallback(false);
      return;
    }

    const timer = window.setTimeout(() => {
      setShowFallback(true);
    }, 6000);

    return () => window.clearTimeout(timer);
  }, [isLoading, reloadKey]);

  const handleReload = () => {
    setIsLoading(true);
    setHasError(false);
    setShowFallback(false);
    setReloadKey((prev) => prev + 1);
  };

  return (
    <main className="relative h-dvh w-screen overflow-hidden bg-white">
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
          <div className="max-w-sm space-y-4">
            {!hasError ? (
              <Loader2 className="mx-auto h-6 w-6 animate-spin text-slate-700" aria-hidden="true" />
            ) : null}

            <p className="text-sm font-medium text-slate-700">
              {hasError
                ? 'Portal tidak dapat dimuat di frame ini.'
                : 'Memuat portal web...'}
            </p>

            {(showFallback || hasError) && (
              <div className="flex flex-wrap items-center justify-center gap-3">
                <button
                  type="button"
                  onClick={handleReload}
                  className="inline-flex min-h-[40px] items-center gap-2 whitespace-nowrap rounded-lg border border-slate-200 bg-white px-4 py-2 text-sm font-medium text-slate-800 transition-colors hover:bg-slate-100"
                >
                  <RotateCw className="h-4 w-4" aria-hidden="true" />
                  <span>Muat Ulang</span>
                </button>
                <a
                  href={PORTAL_URL}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="inline-flex min-h-[40px] items-center gap-2 whitespace-nowrap rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white transition-colors hover:bg-slate-800"
                >
                  <span>Buka Langsung</span>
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
