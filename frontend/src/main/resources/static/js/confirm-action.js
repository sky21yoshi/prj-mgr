/**
 * data-confirm 属性を持つフォーム送信・ボタン／リンククリックに対して確認ダイアログを表示する共通ハンドラ。
 * インライン onclick / onsubmit を使わずに CSP (script-src 'self') 準拠の確認動作を実現します。
 */
(function () {
  'use strict';

  document.addEventListener('submit', function (event) {
    var form = event.target;
    if (!form || !form.getAttribute) {
      return;
    }
    var message = form.getAttribute('data-confirm');
    if (message && !window.confirm(message)) {
      event.preventDefault();
    }
  });

  document.addEventListener('click', function (event) {
    var target = event.target && event.target.closest ? event.target.closest('[data-confirm]') : null;
    if (!target || target.tagName === 'FORM') {
      return;
    }
    var message = target.getAttribute('data-confirm');
    if (message && !window.confirm(message)) {
      event.preventDefault();
    }
  });
})();
