(function (origin, id, payload, insertText) {
  if (location.origin !== origin || window.top !== window) return 'waiting';
  if (/\/(auth|signin|signup)(\/|$)/.test(location.pathname)) return 'waiting';

  const visible = (element) => element.getClientRects().length > 0
    && !element.closest('[inert], [aria-hidden="true"]')
    && getComputedStyle(element).visibility === 'visible';
  const available = (selector) => [...document.querySelectorAll(selector)]
    .find((element) => visible(element) && !element.disabled && element.getAttribute('aria-disabled') !== 'true');
  const dialog = available('[role="dialog"][aria-modal="true"]');
  const drawer = available('[role="dialog"][data-swipe-direction]');
  const newMemo = available('[data-new-memo-trigger]');
  const stateKey = '__memosAndroidComposition';
  let state = window[stateKey];

  if (!state || state.id !== id || (state.stage === 'sidebar' && state.page !== location.pathname)) {
    // A mobile sidebar exposes the same New memo button as the desktop sidebar.
    if (dialog && (!newMemo || !dialog.contains(newMemo))) return 'waiting';
    const navigation = !dialog && available('[data-mobile-navigation-trigger]');
    if (!newMemo && !navigation) return 'waiting';
    state = { id, page: location.pathname, stage: 'sidebar', started: Date.now() };
    window[stateKey] = state;
    if (!newMemo) {
      navigation.click();
      return 'opening';
    }
  }

  if (state.stage === 'sidebar') {
    if (!newMemo || (dialog && !dialog.contains(newMemo))) {
      if (!dialog && !drawer && Date.now() - state.started > 1000) window[stateKey] = null;
      return 'waiting';
    }
    state.stage = 'composer';
    state.started = Date.now();
    state.sidebar = dialog;
    state.composerTitle = newMemo.getAttribute('aria-label');
    newMemo.click();
    return 'opening';
  }

  if (state.result) return state.result;
  if (state.stage === 'images') {
    if (state.dialog.querySelectorAll('[data-reorder-key]').length >= state.photoCount) {
      return state.result = state.textFailed ? 'images-only' : 'done';
    }
    if (!state.dialog.isConnected || Date.now() - state.started > 8000) {
      return state.result = state.textInserted ? 'text-only' : 'unavailable';
    }
    return 'opening';
  }
  if (state.stage === 'reading') return 'opening';
  if (state.stage === 'awaiting-new-composer') {
    const title = dialog && document.getElementById(dialog.getAttribute('aria-labelledby'));
    if (!title || title.textContent.trim() !== state.composerTitle) return 'waiting';
    state.stage = 'composer';
    state.dialog = dialog;
    state.started = Date.now();
  }
  if (state.dialog && state.dialog !== dialog) {
    if (!state.hadExistingDraft) return 'closed';
    state.stage = 'awaiting-new-composer';
    state.dialog = null;
    return 'waiting';
  }
  if (!dialog || dialog === state.sidebar) {
    return Date.now() - state.started > 8000 ? 'unavailable' : 'opening';
  }

  state.dialog = dialog;
  const editor = [...dialog.querySelectorAll('.memo-editor-root[contenteditable="true"], .memo-editor-content textarea, .memo-editor-content [contenteditable="true"]')]
    .find(visible);
  if (!editor) return Date.now() - state.started > 8000 ? 'unavailable' : 'opening';
  const hasDraft = () => (editor.value || editor.textContent).trim() || dialog.querySelector('[data-reorder-key]');
  if (hasDraft()) {
    state.hadExistingDraft = true;
    return 'existing-draft';
  }
  if (!payload) return 'ready';

  const populate = (photos) => {
    if (window[stateKey] !== state) return;
    if (!dialog.isConnected || !visible(editor)) {
      state.result = 'closed';
      return;
    }
    if (hasDraft()) {
      state.hadExistingDraft = true;
      state.stage = 'composer';
      return;
    }

    state.textInserted = Boolean(payload.text) && insertText(origin, payload.text, dialog);
    state.textFailed = Boolean(payload.text) && !state.textInserted;
    if (photos.length === 0) {
      state.result = !state.textFailed && payload.photos.length === 0 ? 'done'
        : state.textInserted ? 'text-only' : 'unavailable';
      return;
    }

    const input = dialog.querySelector('input[type="file"][accept=""][multiple]');
    if (!input || typeof DataTransfer !== 'function') {
      state.result = state.textInserted ? 'text-only' : 'unavailable';
      return;
    }
    try {
      const transfer = new DataTransfer();
      for (const photo of photos) transfer.items.add(photo);
      input.files = transfer.files;
      input.dispatchEvent(new Event('change', { bubbles: true }));
    } catch (error) {
      state.result = state.textInserted ? 'text-only' : 'unavailable';
      return;
    }
    state.photoCount = photos.length;
    state.started = Date.now();
    state.stage = 'images';
  };

  if (payload.photos.length === 0) {
    populate([]);
    return state.result;
  }

  state.stage = 'reading';
  const controller = new AbortController();
  const deadline = setTimeout(() => controller.abort(), 15000);
  Promise.all(payload.photos.map(async ({ url, name, size }) => {
    const response = await fetch(url, { cache: 'no-store', signal: controller.signal });
    const blob = await response.blob();
    if (!response.ok || !blob.type.startsWith('image/') || blob.size !== size) throw new Error('Image unavailable');
    return new File([blob], name, { type: blob.type });
  })).then(populate, () => populate([])).finally(() => clearTimeout(deadline));
  return 'opening';
})
