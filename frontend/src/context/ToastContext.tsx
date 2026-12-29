import React, { createContext, useCallback, useContext, useState } from 'react';

interface ToastAction {
  label: string;
  onClick: () => void;
}

interface Toast {
  id: number;
  type: 'success' | 'error';
  message: string;
  action?: ToastAction;
}

interface ToastContextValue {
  showSuccess: (message: string, action?: ToastAction) => void;
  showError: (message: string) => void;
}

const ToastContext = createContext<ToastContextValue | undefined>(undefined);

export function ToastProvider({ children }: { children: React.ReactNode }) {
  const [toasts, setToasts] = useState<Toast[]>([]);

  const dismiss = useCallback((id: number) => {
    setToasts((prev) => prev.filter((t) => t.id !== id));
  }, []);

  const addToast = useCallback((type: 'success' | 'error', message: string, action?: ToastAction) => {
    const id = Date.now() + Math.random();
    setToasts((prev) => [...prev, { id, type, message, action }]);
    setTimeout(() => dismiss(id), 4500);
  }, [dismiss]);

  const showSuccess = useCallback(
    (msg: string, action?: ToastAction) => addToast('success', msg, action),
    [addToast]
  );
  const showError = useCallback((msg: string) => addToast('error', msg), [addToast]);

  return (
    <ToastContext.Provider value={{ showSuccess, showError }}>
      {children}
      <div className="fixed bottom-20 right-4 md:bottom-4 z-50 flex flex-col gap-2 max-w-sm">
        {toasts.map((t) => (
          <div
            key={t.id}
            role="status"
            className={`flex items-center justify-between gap-3 rounded-xl px-4 py-3 text-sm font-medium text-white shadow-xl animate-ui-enter ${
              t.type === 'success'
                ? 'bg-emerald-600/95 border border-emerald-400/40'
                : 'bg-rose-600/95 border border-rose-400/40'
            }`}
          >
            <span>{t.message}</span>
            {t.action && (
              <button
                type="button"
                onClick={() => {
                  t.action?.onClick();
                  dismiss(t.id);
                }}
                className="rounded-lg bg-white/20 px-2 py-0.5 text-xs font-semibold hover:bg-white/30 cursor-pointer"
              >
                {t.action.label}
              </button>
            )}
          </div>
        ))}
      </div>
    </ToastContext.Provider>
  );
}

export function useToast() {
  const ctx = useContext(ToastContext);
  if (!ctx) {
    throw new Error('useToast must be used within ToastProvider');
  }
  return ctx;
}
