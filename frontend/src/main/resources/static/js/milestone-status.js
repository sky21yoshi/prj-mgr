/**
 * マイルストーン（バージョン）のステータス変更フォームで確認ダイアログを制御するスクリプト。
 *
 * <p>{@code data-milestone-status-form} 属性を持つフォームの送信時、選択値が {@code CLOSED}
 * かつ現在のステータスが {@code CLOSED} 以外の場合に確認ダイアログを表示する。
 * ロードマップ画面で {@code data-open-issue-count} が 1 以上の場合は未完了チケット件数を注意喚起する。
 */
(function () {
  'use strict';

  function bindMilestoneStatusForms() {
    var forms = document.querySelectorAll('form[data-milestone-status-form]');
    forms.forEach(function (form) {
      form.addEventListener('submit', function (event) {
        var select = form.querySelector('select[name="status"]');
        if (!select) {
          return;
        }
        var nextStatus = select.value;
        var currentStatus = form.getAttribute('data-current-status') || '';
        if (nextStatus !== 'CLOSED' || currentStatus === 'CLOSED') {
          return;
        }
        var versionName = form.getAttribute('data-version-name') || 'このマイルストーン';
        var openCountRaw = form.getAttribute('data-open-issue-count');
        var openCount = openCountRaw ? parseInt(openCountRaw, 10) : 0;
        var message;
        if (!isNaN(openCount) && openCount > 0) {
          message =
              '未完了チケットが '
              + openCount
              + ' 件残っています。マイルストーン「'
              + versionName
              + '」を完了にしてもよろしいですか？';
        } else {
          message = 'マイルストーン「' + versionName + '」を完了にしてもよろしいですか？';
        }
        if (!window.confirm(message)) {
          event.preventDefault();
        }
      });
    });
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', bindMilestoneStatusForms);
  } else {
    bindMilestoneStatusForms();
  }
})();
