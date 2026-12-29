import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { notificationApi } from '../api/services';
import { useToast } from '../context/ToastContext';
import { getErrorMessage } from '../api/client';
import type { NotificationItem } from '../types/api';

export function NotificationsPage() {
  const { showError } = useToast();
  const queryClient = useQueryClient();
  const [selected, setSelected] = useState<NotificationItem | null>(null);

  const { data, isLoading } = useQuery({
    queryKey: ['notifications'],
    queryFn: () => notificationApi.getMyNotifications(0, 30),
  });

  const markReadMutation = useMutation({
    mutationFn: (id: string) => notificationApi.markAsRead(id),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['notifications'] }),
    onError: (err) => showError(getErrorMessage(err)),
  });

  const handleOpenNotification = (n: NotificationItem) => {
    setSelected(n);
    if (!n.isRead) {
      markReadMutation.mutate(n.id);
    }
  };

  if (isLoading) return <div className="p-8 text-center text-[var(--text-muted)]">Loading notifications...</div>;

  return (
    <div className="mx-auto max-w-3xl space-y-4">
      <div className="flex items-center justify-between">
        <h1 className="text-xl font-bold text-[var(--text-primary)]">Notifications</h1>
        {data && (
          <span className="text-xs font-medium text-[var(--text-secondary)]">
            Click any alert to view details
          </span>
        )}
      </div>

      {(!data || data.content.length === 0) ? (
        <div className="rounded-xl border border-[var(--border-subtle)] liquid-card p-8 text-center text-sm text-[var(--text-muted)]">
          No notifications yet.
        </div>
      ) : (
        <div className="space-y-2.5">
          {data.content.map((n) => (
            <div
              key={n.id}
              role="button"
              tabIndex={0}
              onClick={() => handleOpenNotification(n)}
              onKeyDown={(e) => {
                if (e.key === 'Enter' || e.key === ' ') {
                  e.preventDefault();
                  handleOpenNotification(n);
                }
              }}
              className={`rounded-2xl border p-4 flex items-center justify-between gap-4 transition-all cursor-pointer hover:border-[#235347] dark:hover:border-[#8EB69B] ${
                n.isRead
                  ? 'border-[var(--border-subtle)] liquid-card'
                  : 'border-[#235347]/40 bg-[#DAF1DE]/45 dark:border-[#8EB69B]/40 dark:bg-[#163832]/65'
              }`}
            >
              <div className="min-w-0 flex-1 space-y-1">
                <div className="flex items-center gap-2">
                  {!n.isRead && (
                    <span className="h-2 w-2 shrink-0 rounded-full bg-[#235347] dark:bg-[#DAF1DE]" />
                  )}
                  <p className="font-semibold text-sm text-[var(--text-primary)] truncate">{n.subject}</p>
                </div>
                <p className="text-xs text-[var(--text-muted)]">
                  {n.eventType} &bull; {new Date(n.createdAt).toLocaleString()} &bull; {n.status}
                </p>
              </div>
              <div className="flex items-center gap-3 shrink-0">
                {!n.isRead && (
                  <button
                    type="button"
                    onClick={(e) => {
                      e.stopPropagation();
                      markReadMutation.mutate(n.id);
                    }}
                    className="rounded-full solid-panel px-3 py-1 text-xs font-semibold text-[var(--accent-primary)] hover:border-[#235347] cursor-pointer"
                  >
                    Mark Read
                  </button>
                )}
                <span className="text-xs font-semibold text-[var(--accent-primary)]">Open →</span>
              </div>
            </div>
          ))}
        </div>
      )}

      {selected && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/55 p-4 backdrop-blur-sm"
          onClick={() => setSelected(null)}
        >
          <div
            className="liquid-card w-full max-w-2xl rounded-3xl border border-[var(--border-subtle)] p-5 sm:p-6 space-y-4 shadow-2xl"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-start justify-between gap-3">
              <div className="space-y-1">
                <div className="flex flex-wrap items-center gap-2">
                  <span className="rounded-full bg-[#235347] px-2.5 py-0.5 text-[10px] font-semibold uppercase tracking-wider text-[#DAF1DE]">
                    {selected.eventType}
                  </span>
                  <span className="rounded-full solid-panel px-2.5 py-0.5 text-[10px] font-semibold text-[var(--text-secondary)]">
                    {selected.status}
                  </span>
                </div>
                <h2 className="font-editorial text-xl font-bold text-[var(--text-primary)]">
                  {selected.subject}
                </h2>
                <p className="text-xs text-[var(--text-muted)]">
                  To: {selected.recipientEmail} &bull; {new Date(selected.createdAt).toLocaleString()}
                </p>
              </div>
              <button
                type="button"
                aria-label="Close notification details"
                onClick={() => setSelected(null)}
                className="rounded-full solid-panel px-3 py-1 text-xs font-semibold text-[var(--text-primary)] hover:border-[#235347] cursor-pointer"
              >
                ✕ Close
              </button>
            </div>

            {selected.htmlBody ? (
              <iframe
                title={selected.subject}
                srcDoc={selected.htmlBody}
                sandbox=""
                className="h-80 w-full rounded-2xl border border-[var(--border-subtle)] bg-white"
              />
            ) : (
              <div className="rounded-2xl border border-[var(--border-subtle)] solid-panel p-4 text-sm text-[var(--text-secondary)]">
                Notification delivered for event <strong>{selected.eventType}</strong>.
              </div>
            )}

            <div className="flex flex-wrap items-center justify-between gap-3 pt-1">
              {selected.referenceId && selected.eventType.startsWith('order.') ? (
                <Link
                  to={`/orders/${selected.referenceId}`}
                  onClick={() => setSelected(null)}
                  className="rounded-full bg-[#0B2B26] px-5 py-2 text-xs font-semibold text-[#DAF1DE] hover:bg-[#163832]"
                >
                  View Order Details →
                </Link>
              ) : (
                <span />
              )}
              <button
                type="button"
                onClick={() => setSelected(null)}
                className="rounded-full border border-[var(--border-strong)] px-4 py-2 text-xs font-semibold text-[var(--text-primary)] hover:bg-white/15 cursor-pointer"
              >
                Done
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
