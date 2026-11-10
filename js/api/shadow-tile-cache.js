const MAX_TILES = 256;
let opening;

function openCache() {
  if (!opening)
    opening = new Promise((resolve, reject) => {
      const request = window.indexedDB.open('trip-app:building-shadow-tiles', 1);
      request.onupgradeneeded = () => {
        const store = request.result.createObjectStore('tiles', { keyPath: 'key' });
        store.createIndex('createdAt', 'createdAt');
      };
      request.onsuccess = () => resolve(request.result);
      request.onerror = () => {
        opening = null;
        reject(request.error);
      };
    });
  return opening;
}

export async function readShadowTiles(keys) {
  const db = await openCache();
  const store = db.transaction('tiles', 'readonly').objectStore('tiles');
  const entries = await Promise.all(
    keys.map(
      key =>
        new Promise((resolve, reject) => {
          const request = store.get(key);
          request.onsuccess = () => resolve(request.result);
          request.onerror = () => reject(request.error);
        })
    )
  );
  return entries.filter(Boolean);
}

export async function writeShadowTiles(entries) {
  const db = await openCache();
  return new Promise((resolve, reject) => {
    const transaction = db.transaction('tiles', 'readwrite');
    const store = transaction.objectStore('tiles');
    entries.forEach(({ key, x, y, bounds, blob, frames }) =>
      store.put({ key, x, y, bounds, blob, frames, createdAt: Date.now() })
    );
    const count = store.count();
    count.onsuccess = () => {
      let excess = count.result - MAX_TILES;
      if (excess <= 0) return;
      const cursor = store.index('createdAt').openCursor();
      cursor.onsuccess = () => {
        if (!cursor.result || excess <= 0) return;
        cursor.result.delete();
        excess--;
        cursor.result.continue();
      };
    };
    transaction.oncomplete = resolve;
    transaction.onerror = () => reject(transaction.error);
    transaction.onabort = () => reject(transaction.error);
  });
}
