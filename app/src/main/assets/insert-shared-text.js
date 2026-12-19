(function (origin, text, scope) {
  if (location.origin !== origin || window.top !== window) return false;

  const selector = [
    '.memo-editor-content textarea',
    '.memo-editor-content [contenteditable="true"]',
    '.memo-editor-root textarea',
    '.memo-editor-root [contenteditable="true"]',
    '.memo-editor-root[contenteditable="true"]',
    '.memo-editor textarea',
    'textarea.memo-editor'
  ].join(',');
  const editors = Array.from((scope || document).querySelectorAll(selector)).filter((editor) => {
    return editor.getClientRects().length > 0 && !editor.disabled && !editor.readOnly
      && !editor.closest('[inert], [aria-hidden="true"]');
  });
  if (editors.length === 0) return false;
  const active = document.activeElement;
  const dialog = active && active.closest('[role="dialog"]');
  const editor = editors.find((candidate) => candidate === active || candidate.contains(active))
    || editors.find((candidate) => dialog && dialog.contains(candidate))
    || (editors.length === 1 ? editors[0] : null);
  if (!editor) return false;

  editor.focus();
  if (editor instanceof HTMLTextAreaElement) {
    const previous = editor.value;
    const value = previous + (previous.trim() ? '\n\n' : '') + text;
    const setter = Object.getOwnPropertyDescriptor(HTMLTextAreaElement.prototype, 'value').set;
    setter.call(editor, value);
    editor.setSelectionRange(value.length, value.length);
    editor.dispatchEvent(new Event('input', { bubbles: true }));
    return true;
  }

  const selection = window.getSelection();
  if (!selection || !editor.isContentEditable) return false;
  const range = document.createRange();
  range.selectNodeContents(editor);
  range.collapse(false);
  selection.removeAllRanges();
  selection.addRange(range);
  const prefix = editor.textContent.trim() ? '\n\n' : '';
  const contents = prefix + text;
  if (typeof DataTransfer === 'function' && typeof ClipboardEvent === 'function') {
    const clipboard = new DataTransfer();
    clipboard.setData('text/plain', contents);
    const paste = new ClipboardEvent('paste', {
      clipboardData: clipboard,
      bubbles: true,
      cancelable: true
    });
    if (!editor.dispatchEvent(paste)) return true;
  }
  return document.execCommand('insertText', false, contents);
})
