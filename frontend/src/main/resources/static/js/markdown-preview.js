// チケット説明欄・コメント欄共通のマークダウン編集／プレビュー切替スクリプト
(function () {
  function getCsrfHeaders() {
    const tokenMeta = document.querySelector('meta[name="_csrf"]');
    const headerMeta = document.querySelector('meta[name="_csrf_header"]');
    const headers = { 'Content-Type': 'application/json' };
    if (tokenMeta && headerMeta) {
      const token = tokenMeta.getAttribute('content');
      const headerName = headerMeta.getAttribute('content');
      if (token && headerName) {
        headers[headerName] = token;
      }
    }
    return headers;
  }

  function initMarkdownEditor(editor) {
    const writeTab = editor.querySelector('[data-md-tab="write"]');
    const previewTab = editor.querySelector('[data-md-tab="preview"]');
    const input = editor.querySelector('[data-md-input]');
    const previewPane = editor.querySelector('[data-md-preview]');
    if (!writeTab || !previewTab || !input || !previewPane) {
      return;
    }

    let activeMode = 'write';
    let requestCounter = 0;

    function showWrite() {
      activeMode = 'write';
      writeTab.classList.add('is-active');
      writeTab.setAttribute('aria-selected', 'true');
      previewTab.classList.remove('is-active');
      previewTab.setAttribute('aria-selected', 'false');
      input.hidden = false;
      previewPane.hidden = true;
    }

    async function renderPreview() {
      const text = input.value || '';
      if (!text.trim()) {
        previewPane.innerHTML = '<p class="md-preview-empty">プレビューする内容がありません。</p>';
        return;
      }
      const currentSeq = ++requestCounter;
      previewPane.innerHTML = '<p class="md-preview-empty">プレビューを生成しています...</p>';
      try {
        const response = await fetch('/markdown/preview', {
          method: 'POST',
          credentials: 'same-origin',
          headers: getCsrfHeaders(),
          body: JSON.stringify({ text: text })
        });
        if (currentSeq !== requestCounter || activeMode !== 'preview') {
          return;
        }
        if (response.status === 401) {
          previewPane.innerHTML =
            '<p class="md-preview-error">セッションが切れました。再度ログインしてください。</p>';
          return;
        }
        if (!response.ok) {
          previewPane.innerHTML =
            '<p class="md-preview-error">プレビューの生成に失敗しました。時間をおいて再試行してください。</p>';
          return;
        }
        const data = await response.json();
        const html = data && typeof data.html === 'string' ? data.html : '';
        if (!html.trim()) {
          previewPane.innerHTML = '<p class="md-preview-empty">プレビューする内容がありません。</p>';
        } else {
          previewPane.innerHTML = html;
        }
      } catch (err) {
        if (currentSeq !== requestCounter || activeMode !== 'preview') {
          return;
        }
        previewPane.innerHTML =
          '<p class="md-preview-error">通信エラーが発生したためプレビューを表示できませんでした。</p>';
      }
    }

    function showPreview() {
      activeMode = 'preview';
      previewTab.classList.add('is-active');
      previewTab.setAttribute('aria-selected', 'true');
      writeTab.classList.remove('is-active');
      writeTab.setAttribute('aria-selected', 'false');
      // プレビュー表示中もフォーム送信時に原文が欠落しないよう disabled にはせず非表示のみ行う
      input.hidden = true;
      previewPane.hidden = false;
      renderPreview();
    }

    writeTab.addEventListener('click', showWrite);
    previewTab.addEventListener('click', showPreview);

    // テンプレート適用等で外部から textarea の値が更新された場合の再描画フック
    input.addEventListener('md:refresh', function () {
      if (activeMode === 'preview') {
        renderPreview();
      }
    });
  }

  document.addEventListener('DOMContentLoaded', function () {
    document.querySelectorAll('[data-markdown-editor]').forEach(initMarkdownEditor);
  });
})();
