// チケット一覧画面のチェックボックス選択状態・件数表示・一括操作ボタン制御を行うスクリプト
(function () {
  'use strict';

  function initIssueListSelection() {
    var selectAll = document.getElementById('issue-select-all');
    var checkboxes = Array.prototype.slice.call(
        document.querySelectorAll('.issue-select-checkbox'));
    var countEl = document.getElementById('issue-selected-count');
    var bulkEditBtn = document.getElementById('issue-bulk-edit-btn');
    var exportBtn = document.getElementById('issue-export-csv-btn');
    var bulkEditForm = document.getElementById('issue-bulk-edit-nav-form');
    var exportForm = document.getElementById('issue-csv-export-form');

    if (checkboxes.length === 0) {
      return;
    }

    function getSelectedIds() {
      return checkboxes
          .filter(function (cb) {
            return cb.checked;
          })
          .map(function (cb) {
            return cb.value;
          });
    }

    function updateUi() {
      var selected = getSelectedIds();
      var count = selected.length;
      if (countEl) {
        var tpl = countEl.getAttribute('data-selected-template') || '{0} 件選択中';
        countEl.textContent = tpl.replace('{0}', String(count));
      }
      if (bulkEditBtn) {
        bulkEditBtn.disabled = count === 0;
      }
      if (exportBtn) {
        exportBtn.disabled = count === 0;
      }
      if (selectAll) {
        selectAll.checked = count > 0 && count === checkboxes.length;
        selectAll.indeterminate = count > 0 && count < checkboxes.length;
      }
    }

    function populateHiddenIds(form, ids) {
      var container = form.querySelector('.selected-ids-container');
      if (!container) {
        return;
      }
      container.innerHTML = '';
      ids.forEach(function (id) {
        var input = document.createElement('input');
        input.type = 'hidden';
        input.name = 'issueIds';
        input.value = id;
        container.appendChild(input);
      });
    }

    if (selectAll) {
      selectAll.addEventListener('change', function () {
        var checked = selectAll.checked;
        checkboxes.forEach(function (cb) {
          cb.checked = checked;
        });
        updateUi();
      });
    }

    checkboxes.forEach(function (cb) {
      cb.addEventListener('change', updateUi);
    });

    if (bulkEditForm) {
      bulkEditForm.addEventListener('submit', function (event) {
        var selected = getSelectedIds();
        if (selected.length === 0) {
          event.preventDefault();
          return;
        }
        populateHiddenIds(bulkEditForm, selected);
      });
    }

    if (exportForm) {
      exportForm.addEventListener('submit', function (event) {
        var selected = getSelectedIds();
        if (selected.length === 0) {
          event.preventDefault();
          return;
        }
        populateHiddenIds(exportForm, selected);
      });
    }

    updateUi();
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initIssueListSelection);
  } else {
    initIssueListSelection();
  }
})();
