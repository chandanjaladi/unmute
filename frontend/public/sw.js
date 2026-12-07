// Unmute's service worker: shows push alerts (such as "Asha asked for you") even when no Unmute tab
// is open, and opens the app at the right page when one is clicked. It caches nothing.

/**
 * Shows a push alert. The payload is JSON: { title, body, url }.
 *
 * @param {PushEvent} event - The push.
 */
self.addEventListener('push', (event) => {
  let data;
  try {
    data = event.data ? event.data.json() : {};
  } catch {
    data = { title: 'Unmute', body: event.data ? event.data.text() : '' };
  }
  event.waitUntil(
    self.registration.showNotification(data.title || 'Unmute', {
      body: data.body || '',
      icon: '/favicon.svg',
      badge: '/favicon.svg',
      tag: 'unmute-alert',
      renotify: true,
      data: { url: data.url || '/' },
    }),
  );
});

/**
 * Opens (or focuses) the app at the alert's page when the alert is clicked.
 *
 * @param {NotificationEvent} event - The click.
 */
self.addEventListener('notificationclick', (event) => {
  event.notification.close();
  const url = new URL(event.notification.data?.url || '/', self.location.origin).href;
  event.waitUntil(
    self.clients.matchAll({ type: 'window', includeUncontrolled: true }).then((windows) => {
      const open = windows.find((w) => new URL(w.url).origin === self.location.origin);
      if (open) {
        return open.focus().then((w) => (w && 'navigate' in w ? w.navigate(url) : undefined)).catch(() => undefined);
      }
      return self.clients.openWindow(url);
    }),
  );
});
