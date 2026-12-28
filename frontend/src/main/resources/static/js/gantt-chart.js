(() => {
  'use strict';

  const MS_PER_DAY = 24 * 60 * 60 * 1000;
  const MAX_VISUAL_DEPTH = 5;
  const ROW_HEIGHT_NORMAL = 46;
  const ROW_HEIGHT_COMPACT = 34;
  const SVG_NS = 'http://www.w3.org/2000/svg';
  const DEFAULT_WEEKDAY_LABELS = ['日', '月', '火', '水', '木', '金', '土'];
  const DEFAULT_HOLIDAY_TYPE_LABELS = {
    NATIONAL: '国民の祝日',
    COMPANY: '会社休日',
    OTHER: 'その他休日',
  };

  const SCALE_CONFIG = {
    day: { dayWidth: 32, shiftMonths: 1 },
    week: { dayWidth: 14, shiftMonths: 3 },
    month: { dayWidth: 5, shiftMonths: 6 },
  };

  /** YYYY-MM-DD を UTC 00:00 の Date へ変換する（タイムゾーンによる 1 日ズレ防止）。 */
  function parseIsoDate(iso) {
    if (!iso || typeof iso !== 'string') {
      return null;
    }
    const parts = iso.split('-');
    if (parts.length !== 3) {
      return null;
    }
    const year = Number(parts[0]);
    const month = Number(parts[1]);
    const day = Number(parts[2]);
    if (!Number.isInteger(year) || !Number.isInteger(month) || !Number.isInteger(day)) {
      return null;
    }
    return new Date(Date.UTC(year, month - 1, day));
  }

  function formatIsoDate(date) {
    const y = date.getUTCFullYear();
    const m = String(date.getUTCMonth() + 1).padStart(2, '0');
    const d = String(date.getUTCDate()).padStart(2, '0');
    return `${y}-${m}-${d}`;
  }

  function addDays(date, days) {
    return new Date(date.getTime() + days * MS_PER_DAY);
  }

  function addMonths(date, months) {
    const y = date.getUTCFullYear();
    const m = date.getUTCMonth() + months;
    const d = date.getUTCDate();
    const target = new Date(Date.UTC(y, m, 1));
    const lastDay = new Date(Date.UTC(target.getUTCFullYear(), target.getUTCMonth() + 1, 0)).getUTCDate();
    target.setUTCDate(Math.min(d, lastDay));
    return target;
  }

  function diffDays(start, end) {
    return Math.round((end.getTime() - start.getTime()) / MS_PER_DAY);
  }

  function init() {
    const dataEl = document.getElementById('gantt-data');
    const scrollContainer = document.getElementById('gantt-scroll-container');
    const canvas = document.getElementById('gantt-canvas');
    const tooltip = document.getElementById('gantt-tooltip');
    const rangeLabel = document.getElementById('gantt-range-label');
    const showActualCheckbox = document.getElementById('gantt-show-actual');
    const showProgressLineCheckbox = document.getElementById('gantt-show-progress-line');
    const progressLineDateInput = document.getElementById('gantt-progress-line-date');

    if (!dataEl) {
      return;
    }

    function msg(attrName, fallback) {
      return (
        dataEl.getAttribute(attrName) ||
        (canvas && canvas.getAttribute(attrName)) ||
        fallback
      );
    }

    const weekdaysRaw = msg('data-weekdays', '');
    const WEEKDAY_LABELS = weekdaysRaw
      ? weekdaysRaw.split(',').map((s) => s.trim())
      : DEFAULT_WEEKDAY_LABELS;
    const HOLIDAY_TYPE_LABELS = {
      NATIONAL: msg('data-holiday-national', DEFAULT_HOLIDAY_TYPE_LABELS.NATIONAL),
      COMPANY: msg('data-holiday-company', DEFAULT_HOLIDAY_TYPE_LABELS.COMPANY),
      OTHER: msg('data-holiday-other', DEFAULT_HOLIDAY_TYPE_LABELS.OTHER),
    };
    const holidayDefaultLabel = msg('data-holiday-default', '休日');
    const rangeSep = msg('data-fmt-range-sep', ' 〜 ');
    const fmtYearMonth = msg('data-fmt-year-month', '{0}年{1}月');
    const fmtMonth = msg('data-fmt-month', '{0}月');
    const headerTicket = msg('data-header-ticket', 'チケット');
    const headerStatus = msg('data-header-status', 'ステータス');
    const headerAssignee = msg('data-header-assignee', '担当者');
    const headerMilestone = msg('data-header-milestone', 'マイルストーン');
    const ttProject = msg('data-tt-project', 'プロジェクト');
    const ttStatus = msg('data-tt-status', 'ステータス');
    const ttAssignee = msg('data-tt-assignee', '担当者');
    const ttStartDate = msg('data-tt-start-date', '開始予定日');
    const ttDueDate = msg('data-tt-due-date', '期日');
    const ttActualStart = msg('data-tt-actual-start', '開始日（実績）');
    const ttActualEnd = msg('data-tt-actual-end', '完了日（実績）');
    const ttDoneRatio = msg('data-tt-done-ratio', '進捗率');
    const ttUnassigned = msg('data-tt-unassigned', '未割り当て');
    const ttUnset = msg('data-tt-unset', '未設定');
    const ttGroupSuffix = msg('data-tt-group-suffix', '（グループ）');
    const ttDelayed = msg('data-tt-delayed', '※ 期日超過（遅延）');
    const ttHolidayType = msg('data-tt-holiday-type', '区分');
    const ttDate = msg('data-tt-date', '日付');
    const ttVersion = msg('data-tt-version', 'バージョン');
    const ttMilestonePrefix = msg('data-tt-milestone-prefix', 'マイルストーン: ');
    const ttMoreTemplate = msg('data-tt-more-template', '{0} 他{1}件');
    const ariaExpand = msg('data-aria-expand', '子チケットを展開');
    const ariaCollapse = msg('data-aria-collapse', '子チケットを折りたたむ');
    const ariaProgressTemplate = msg('data-aria-progress-template', '#{0} {1} 進捗 {2}%');

    let ganttData;
    try {
      ganttData = JSON.parse(dataEl.textContent || '{}');
    } catch (err) {
      console.error('ガントチャートデータの解析に失敗しました:', err);
      return;
    }

    const items = Array.isArray(ganttData.items) ? ganttData.items : [];
    const milestones = Array.isArray(ganttData.milestones) ? ganttData.milestones : [];
    const holidays = Array.isArray(ganttData.holidays) ? ganttData.holidays : [];
    const holidayMap = new Map();
    holidays.forEach((h) => {
      if (h && h.date) {
        holidayMap.set(h.date, h);
      }
    });
    const todayDate = parseIsoDate(ganttData.today) || new Date();
    const initialStart = parseIsoDate(ganttData.rangeStart) || addMonths(todayDate, -1);
    const initialEnd = parseIsoDate(ganttData.rangeEnd) || addMonths(todayDate, 1);

    if (rangeLabel) {
      rangeLabel.textContent = `${formatIsoDate(initialStart)}${rangeSep}${formatIsoDate(initialEnd)}`;
    }
    if (progressLineDateInput && !progressLineDateInput.value) {
      progressLineDateInput.value = formatIsoDate(todayDate);
    }

    if (!scrollContainer || !canvas || items.length === 0) {
      return;
    }

    const itemById = new Map();
    items.forEach((item) => itemById.set(item.id, item));

    const state = {
      scale: 'day',
      viewStart: initialStart,
      viewEnd: initialEnd,
      showActual: true,
      showProgressLine: false,
      progressLineDate: todayDate,
      collapsedIds: new Set(),
    };

    function isHiddenByAncestor(item) {
      let parentId = item.displayParentId;
      const seen = new Set();
      while (parentId != null && !seen.has(parentId)) {
        seen.add(parentId);
        if (state.collapsedIds.has(parentId)) {
          return true;
        }
        const parent = itemById.get(parentId);
        parentId = parent ? parent.displayParentId : null;
      }
      return false;
    }

    function showTooltip(targetEvent, lines, title, delayed) {
      if (!tooltip) {
        return;
      }
      tooltip.textContent = '';
      const titleEl = document.createElement('div');
      titleEl.className = 'gantt-tooltip-title';
      titleEl.textContent = title;
      tooltip.appendChild(titleEl);

      lines.forEach(([label, value]) => {
        const row = document.createElement('div');
        row.className = 'gantt-tooltip-row';
        const l = document.createElement('span');
        l.className = 'gantt-tooltip-label';
        l.textContent = label;
        const v = document.createElement('span');
        v.textContent = value;
        row.appendChild(l);
        row.appendChild(v);
        tooltip.appendChild(row);
      });

      if (delayed) {
        const d = document.createElement('div');
        d.className = 'gantt-tooltip-delayed';
        d.textContent = ttDelayed;
        tooltip.appendChild(d);
      }

      tooltip.style.display = 'block';
      tooltip.setAttribute('aria-hidden', 'false');
      positionTooltip(targetEvent);
    }

    function positionTooltip(event) {
      if (!tooltip || tooltip.style.display === 'none') {
        return;
      }
      let x;
      let y;
      if (event && typeof event.clientX === 'number') {
        x = event.clientX + 14;
        y = event.clientY + 14;
      } else if (event && event.target && typeof event.target.getBoundingClientRect === 'function') {
        const rect = event.target.getBoundingClientRect();
        x = rect.left + 12;
        y = rect.bottom + 8;
      } else {
        return;
      }

      const rect = tooltip.getBoundingClientRect();
      const maxX = window.innerWidth - rect.width - 12;
      const maxY = window.innerHeight - rect.height - 12;
      tooltip.style.left = `${Math.max(8, Math.min(x, maxX))}px`;
      tooltip.style.top = `${Math.max(8, Math.min(y, maxY))}px`;
    }

    function hideTooltip() {
      if (!tooltip) {
        return;
      }
      tooltip.style.display = 'none';
      tooltip.setAttribute('aria-hidden', 'true');
    }

    function bindIssueTooltip(el, item) {
      const assigneeText = item.assigneeName
        ? item.assigneeName
        : item.assigneeGroupName
          ? `${item.assigneeGroupName}${ttGroupSuffix}`
          : ttUnassigned;
      const lines = [
        [ttProject, item.projectName || '-'],
        [ttStatus, item.statusName || '-'],
        [ttAssignee, assigneeText],
        [ttStartDate, item.startDate || ttUnset],
        [ttDueDate, item.dueDate || ttUnset],
        [ttActualStart, item.actualStartDate || ttUnset],
        [ttActualEnd, item.actualEndDate || ttUnset],
        [ttDoneRatio, `${item.doneRatio ?? 0}%`],
      ];
      const title = `#${item.id} ${item.subject || ''}`;
      el.addEventListener('mouseenter', (e) => showTooltip(e, lines, title, Boolean(item.delayed)));
      el.addEventListener('mousemove', (e) => positionTooltip(e));
      el.addEventListener('mouseleave', hideTooltip);
      el.addEventListener('focus', (e) => showTooltip(e, lines, title, Boolean(item.delayed)));
      el.addEventListener('blur', hideTooltip);
    }

    function navigateToIssue(issueId) {
      window.location.href = `/issues/${issueId}`;
    }

    function render() {
      const config = SCALE_CONFIG[state.scale] || SCALE_CONFIG.day;
      const dayWidth = config.dayWidth;
      const totalDays = Math.max(1, diffDays(state.viewStart, state.viewEnd) + 1);
      const trackWidth = totalDays * dayWidth;

      if (rangeLabel) {
        rangeLabel.textContent = `${formatIsoDate(state.viewStart)}${rangeSep}${formatIsoDate(state.viewEnd)}`;
      }
      scrollContainer.classList.toggle('gantt-compact', !state.showActual);

      canvas.textContent = '';

      // 1. ヘッダー行
      const headerRow = document.createElement('div');
      headerRow.className = 'gantt-header-row';

      const leftHeader = document.createElement('div');
      leftHeader.className = 'gantt-left-header';
      const lhTitle = document.createElement('span');
      lhTitle.textContent = headerTicket;
      const lhStatus = document.createElement('span');
      lhStatus.textContent = headerStatus;
      const lhAssignee = document.createElement('span');
      lhAssignee.className = 'gantt-left-header-assignee';
      lhAssignee.textContent = headerAssignee;
      leftHeader.append(lhTitle, lhStatus, lhAssignee);
      headerRow.appendChild(leftHeader);

      const timelineHeader = document.createElement('div');
      timelineHeader.className = 'gantt-timeline-header';
      timelineHeader.style.width = `${trackWidth}px`;

      const upperHeader = document.createElement('div');
      upperHeader.className = 'gantt-header-upper';
      const lowerHeader = document.createElement('div');
      lowerHeader.className = 'gantt-header-lower';

      // 上段：年月セル（月単位でまとめる）
      let cursor = new Date(state.viewStart.getTime());
      while (cursor <= state.viewEnd) {
        const y = cursor.getUTCFullYear();
        const m = cursor.getUTCMonth();
        const monthEnd = new Date(Date.UTC(y, m + 1, 0));
        const segmentEnd = monthEnd < state.viewEnd ? monthEnd : state.viewEnd;
        const startIdx = diffDays(state.viewStart, cursor);
        const spanDays = diffDays(cursor, segmentEnd) + 1;

        const cell = document.createElement('div');
        cell.className = 'gantt-header-upper-cell';
        cell.style.left = `${startIdx * dayWidth}px`;
        cell.style.width = `${spanDays * dayWidth}px`;
        cell.textContent = fmtYearMonth.replace('{0}', String(y)).replace('{1}', String(m + 1));
        upperHeader.appendChild(cell);

        cursor = addDays(segmentEnd, 1);
      }

      // 下段：粒度別目盛り（日 / 週 / 月）
      const weekendColumns = [];
      const holidayColumns = [];
      const gridlineOffsets = [];
      if (state.scale === 'day') {
        for (let i = 0; i < totalDays; i++) {
          const d = addDays(state.viewStart, i);
          const dateStr = formatIsoDate(d);
          const dow = d.getUTCDay();
          const holiday = holidayMap.get(dateStr);
          const cell = document.createElement('div');
          cell.className = 'gantt-header-lower-cell';
          cell.style.left = `${i * dayWidth}px`;
          cell.style.width = `${dayWidth}px`;
          if (dow === 6) {
            cell.classList.add('weekend-sat');
            weekendColumns.push({ left: i * dayWidth, width: dayWidth, type: 'sat' });
          } else if (dow === 0) {
            cell.classList.add('weekend-sun');
            weekendColumns.push({ left: i * dayWidth, width: dayWidth, type: 'sun' });
          }
          if (holiday) {
            cell.classList.add('is-holiday');
            cell.title = holiday.name;
            holidayColumns.push({ left: i * dayWidth, width: dayWidth });
            const typeLabel = HOLIDAY_TYPE_LABELS[holiday.holidayType] || holidayDefaultLabel;
            cell.addEventListener('mouseenter', (e) =>
              showTooltip(e, [[ttHolidayType, typeLabel], [ttDate, dateStr]], holiday.name, false)
            );
            cell.addEventListener('mousemove', (e) => positionTooltip(e));
            cell.addEventListener('mouseleave', hideTooltip);
          }
          if (diffDays(todayDate, d) === 0) {
            cell.classList.add('is-today');
          }
          const dayNum = document.createElement('span');
          dayNum.textContent = String(d.getUTCDate());
          const dowEl = document.createElement('span');
          dowEl.textContent = WEEKDAY_LABELS[dow];
          cell.append(dayNum, dowEl);
          lowerHeader.appendChild(cell);
          gridlineOffsets.push(i * dayWidth);
        }
      } else if (state.scale === 'week') {
        let i = 0;
        while (i < totalDays) {
          const d = addDays(state.viewStart, i);
          const dow = d.getUTCDay();
          // 月曜始まりを基準に週区切りを揃える
          const daysUntilSunday = dow === 0 ? 0 : 7 - dow;
          const span = Math.min(daysUntilSunday + 1, totalDays - i);
          const cell = document.createElement('div');
          cell.className = 'gantt-header-lower-cell';
          cell.style.left = `${i * dayWidth}px`;
          cell.style.width = `${span * dayWidth}px`;
          cell.textContent = `${d.getUTCMonth() + 1}/${d.getUTCDate()}`;
          lowerHeader.appendChild(cell);
          gridlineOffsets.push(i * dayWidth);
          i += span;
        }
      } else {
        let mCursor = new Date(state.viewStart.getTime());
        while (mCursor <= state.viewEnd) {
          const y = mCursor.getUTCFullYear();
          const m = mCursor.getUTCMonth();
          const monthEnd = new Date(Date.UTC(y, m + 1, 0));
          const segEnd = monthEnd < state.viewEnd ? monthEnd : state.viewEnd;
          const startIdx = diffDays(state.viewStart, mCursor);
          const span = diffDays(mCursor, segEnd) + 1;
          const cell = document.createElement('div');
          cell.className = 'gantt-header-lower-cell';
          cell.style.left = `${startIdx * dayWidth}px`;
          cell.style.width = `${span * dayWidth}px`;
          cell.textContent = fmtMonth.replace('{0}', String(m + 1));
          lowerHeader.appendChild(cell);
          gridlineOffsets.push(startIdx * dayWidth);
          mCursor = addDays(segEnd, 1);
        }
      }

      timelineHeader.append(upperHeader, lowerHeader);
      headerRow.appendChild(timelineHeader);
      canvas.appendChild(headerRow);

      // マイルストーン一覧（表示期間内・同日グループ化で重複回避）
      const milestonesByDate = new Map();
      milestones.forEach((ms) => {
        const d = parseIsoDate(ms.dueDate);
        if (!d) {
          return;
        }
        const offset = diffDays(state.viewStart, d);
        if (offset < 0 || offset >= totalDays) {
          return;
        }
        const key = ms.dueDate;
        if (!milestonesByDate.has(key)) {
          milestonesByDate.set(key, { offset, items: [] });
        }
        milestonesByDate.get(key).items.push(ms);
      });

      if (milestones.length > 0) {
        const msRow = document.createElement('div');
        msRow.className = 'gantt-milestone-row';

        const msLeft = document.createElement('div');
        msLeft.className = 'gantt-milestone-left';
        msLeft.textContent = headerMilestone;
        msRow.appendChild(msLeft);

        const msTrack = document.createElement('div');
        msTrack.className = 'gantt-milestone-track';
        msTrack.style.width = `${trackWidth}px`;

        milestonesByDate.forEach((group, dateStr) => {
          const chip = document.createElement('span');
          chip.className = 'gantt-milestone-chip';
          chip.style.left = `${group.offset * dayWidth + dayWidth / 2}px`;
          const diamond = document.createElement('span');
          diamond.className = 'gantt-milestone-diamond';
          const label = document.createElement('span');
          if (group.items.length === 1) {
            label.textContent = group.items[0].name;
          } else {
            label.textContent = ttMoreTemplate
              .replace('{0}', group.items[0].name)
              .replace('{1}', String(group.items.length - 1));
          }
          chip.append(diamond, label);

          const msLines = group.items.map((m) => [
            m.projectName || ttVersion,
            `${m.name} (${m.status || ''})`,
          ]);
          chip.addEventListener('mouseenter', (e) =>
            showTooltip(e, msLines, `${ttMilestonePrefix}${dateStr}`, false)
          );
          chip.addEventListener('mousemove', (e) => positionTooltip(e));
          chip.addEventListener('mouseleave', hideTooltip);
          msTrack.appendChild(chip);
        });

        msRow.appendChild(msTrack);
        canvas.appendChild(msRow);
      }

      // 2. ボディ（各チケット行）
      const body = document.createElement('div');
      body.className = 'gantt-body';

      const todayOffset = diffDays(state.viewStart, todayDate);
      const showTodayLine = todayOffset >= 0 && todayOffset < totalDays;
      const todayLeftPx = todayOffset * dayWidth + Math.floor(dayWidth / 2);
      const visibleItems = [];

      items.forEach((item) => {
        if (isHiddenByAncestor(item)) {
          return;
        }
        visibleItems.push(item);

        const row = document.createElement('div');
        row.className = 'gantt-row';
        if (item.delayed) {
          row.classList.add('is-delayed');
        }
        row.dataset.issueId = String(item.id);

        // 左ペインセル
        const leftCell = document.createElement('div');
        leftCell.className = 'gantt-left-cell';

        const subjectCell = document.createElement('div');
        subjectCell.className = 'gantt-subject-cell';
        const visualDepth = Math.min(Math.max(item.depth || 0, 0), MAX_VISUAL_DEPTH);
        subjectCell.style.paddingLeft = `${visualDepth * 16}px`;

        if (item.hasChildren) {
          const toggleBtn = document.createElement('button');
          toggleBtn.type = 'button';
          toggleBtn.className = 'gantt-toggle-btn';
          const collapsed = state.collapsedIds.has(item.id);
          toggleBtn.textContent = collapsed ? '▶' : '▼';
          toggleBtn.setAttribute('aria-expanded', String(!collapsed));
          toggleBtn.setAttribute('aria-label', collapsed ? ariaExpand : ariaCollapse);
          toggleBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            if (state.collapsedIds.has(item.id)) {
              state.collapsedIds.delete(item.id);
            } else {
              state.collapsedIds.add(item.id);
            }
            render();
          });
          subjectCell.appendChild(toggleBtn);
        } else {
          const spacer = document.createElement('span');
          spacer.className = 'gantt-toggle-spacer';
          subjectCell.appendChild(spacer);
        }

        if (visualDepth > 0) {
          const prefix = document.createElement('span');
          prefix.className = 'gantt-child-prefix';
          prefix.textContent = '└';
          subjectCell.appendChild(prefix);
        }

        const link = document.createElement('a');
        link.className = 'gantt-issue-link';
        link.href = `/issues/${item.id}`;
        const idSpan = document.createElement('span');
        idSpan.className = 'gantt-issue-id';
        idSpan.textContent = `#${item.id}`;
        link.appendChild(idSpan);
        link.appendChild(document.createTextNode(item.subject || ''));
        bindIssueTooltip(link, item);
        subjectCell.appendChild(link);

        const statusBadge = document.createElement('span');
        statusBadge.className = 'gantt-status-badge';
        if (item.closed) {
          statusBadge.classList.add('is-closed');
        } else if (item.delayed) {
          statusBadge.classList.add('is-delayed');
        }
        statusBadge.textContent = item.statusName || '';

        const assigneeCell = document.createElement('span');
        assigneeCell.className = 'gantt-assignee-cell';
        assigneeCell.textContent = item.assigneeName
          ? item.assigneeName
          : item.assigneeGroupName
            ? `${item.assigneeGroupName}`
            : '-';

        leftCell.append(subjectCell, statusBadge, assigneeCell);
        row.appendChild(leftCell);

        // 右ペイン（タイムライントラック）
        const trackCell = document.createElement('div');
        trackCell.className = 'gantt-track-cell';
        trackCell.style.width = `${trackWidth}px`;

        // 背景：週末・祝日・グリッド線
        weekendColumns.forEach((wc) => {
          const bg = document.createElement('div');
          bg.className = `gantt-bg-weekend ${wc.type}`;
          bg.style.left = `${wc.left}px`;
          bg.style.width = `${wc.width}px`;
          trackCell.appendChild(bg);
        });
        holidayColumns.forEach((hc) => {
          const hbg = document.createElement('div');
          hbg.className = 'gantt-bg-holiday';
          hbg.style.left = `${hc.left}px`;
          hbg.style.width = `${hc.width}px`;
          trackCell.appendChild(hbg);
        });
        gridlineOffsets.forEach((offsetPx) => {
          const gl = document.createElement('div');
          gl.className = 'gantt-bg-gridline';
          gl.style.left = `${offsetPx}px`;
          trackCell.appendChild(gl);
        });

        // マイルストーン縦線
        milestonesByDate.forEach((group) => {
          const ml = document.createElement('div');
          ml.className = 'gantt-milestone-line';
          ml.style.left = `${group.offset * dayWidth + Math.floor(dayWidth / 2)}px`;
          trackCell.appendChild(ml);
        });

        // 今日ライン
        if (showTodayLine) {
          const tl = document.createElement('div');
          tl.className = 'gantt-today-line';
          tl.style.left = `${todayLeftPx}px`;
          trackCell.appendChild(tl);
        }

        // 予定バー / 単日マーカー（上段）
        renderPlanElement(trackCell, item, state.viewStart, totalDays, dayWidth);

        // 実績バー / 単日マーカー（下段）
        if (state.showActual) {
          renderActualElement(trackCell, item, todayDate, state.viewStart, totalDays, dayWidth);
        }

        row.appendChild(trackCell);
        body.appendChild(row);
      });

      // 3. イナズマ線（進捗線）SVG オーバーレイ
      if (state.showProgressLine && visibleItems.length > 0) {
        renderProgressLineSvg(
          body,
          visibleItems,
          state.progressLineDate || todayDate,
          state.viewStart,
          trackWidth,
          dayWidth,
          state.showActual ? ROW_HEIGHT_NORMAL : ROW_HEIGHT_COMPACT
        );
      }

      canvas.appendChild(body);
    }

    function computeProgressLineX(item, baseDate, baseX, viewStart, dayWidth) {
      const start = parseIsoDate(item.startDate);
      const due = parseIsoDate(item.dueDate);
      if (!start || !due || start > due) {
        return baseX;
      }
      const ratio = Math.min(100, Math.max(0, Number(item.doneRatio) || 0));
      // 完了済み（100% または完了扱い）かつ期日 <= 基準日は基準線上を真っ直ぐ通過
      if ((ratio >= 100 || item.closed) && due <= baseDate) {
        return baseX;
      }
      // 未着手（0% かつ未クローズ）で開始予定日 > 基準日も基準線上を通過
      if (ratio <= 0 && !item.closed && start > baseDate) {
        return baseX;
      }
      const barLeft = diffDays(viewStart, start) * dayWidth;
      const barWidth = (diffDays(start, due) + 1) * dayWidth;
      return barLeft + (barWidth * ratio) / 100;
    }

    function renderProgressLineSvg(
      bodyEl,
      visibleItems,
      baseDate,
      viewStart,
      trackWidth,
      dayWidth,
      rowHeight
    ) {
      const bodyHeight = visibleItems.length * rowHeight;
      const baseX = (diffDays(viewStart, baseDate) + 0.5) * dayWidth;

      const svg = document.createElementNS(SVG_NS, 'svg');
      svg.setAttribute('class', 'gantt-progress-line-svg');
      svg.setAttribute('width', String(trackWidth));
      svg.setAttribute('height', String(bodyHeight));
      svg.setAttribute('viewBox', `0 0 ${trackWidth} ${bodyHeight}`);
      svg.setAttribute('aria-hidden', 'true');

      // 基準日ガイド線
      const baseLine = document.createElementNS(SVG_NS, 'line');
      baseLine.setAttribute('class', 'gantt-progress-base-line');
      baseLine.setAttribute('x1', String(baseX));
      baseLine.setAttribute('y1', '0');
      baseLine.setAttribute('x2', String(baseX));
      baseLine.setAttribute('y2', String(bodyHeight));
      svg.appendChild(baseLine);

      const points = [`${baseX},0`];
      const dots = [];
      visibleItems.forEach((item, idx) => {
        const y = (idx + 0.5) * rowHeight;
        const x = computeProgressLineX(item, baseDate, baseX, viewStart, dayWidth);
        points.push(`${x},${y}`);
        dots.push({ x, y });
      });
      points.push(`${baseX},${bodyHeight}`);

      const polyline = document.createElementNS(SVG_NS, 'polyline');
      polyline.setAttribute('class', 'gantt-progress-polyline');
      polyline.setAttribute('points', points.join(' '));
      svg.appendChild(polyline);

      dots.forEach((pt) => {
        const dot = document.createElementNS(SVG_NS, 'circle');
        dot.setAttribute('class', 'gantt-progress-dot');
        dot.setAttribute('cx', String(pt.x));
        dot.setAttribute('cy', String(pt.y));
        dot.setAttribute('r', '3.5');
        svg.appendChild(dot);
      });

      bodyEl.appendChild(svg);
    }

    function renderPlanElement(trackCell, item, viewStart, totalDays, dayWidth) {
      const start = parseIsoDate(item.startDate);
      const due = parseIsoDate(item.dueDate);
      if (!start && !due) {
        return;
      }

      if (start && due && start <= due) {
        const startIdx = diffDays(viewStart, start);
        const endIdx = diffDays(viewStart, due);
        if (endIdx < 0 || startIdx >= totalDays) {
          return;
        }
        const bar = document.createElement('div');
        bar.className = 'gantt-plan-bar';
        if (item.closed) {
          bar.classList.add('is-closed');
        } else if (item.delayed) {
          bar.classList.add('is-delayed');
        }
        bar.tabIndex = 0;
        bar.setAttribute('role', 'link');
        bar.setAttribute(
          'aria-label',
          ariaProgressTemplate
            .replace('{0}', String(item.id))
            .replace('{1}', item.subject || '')
            .replace('{2}', String(item.doneRatio ?? 0))
        );

        const leftPx = startIdx * dayWidth;
        const widthPx = Math.max(dayWidth, (endIdx - startIdx + 1) * dayWidth);
        bar.style.left = `${leftPx}px`;
        bar.style.width = `${widthPx}px`;

        const ratio = Math.min(100, Math.max(0, Number(item.doneRatio) || 0));
        if (ratio > 0) {
          const progress = document.createElement('div');
          progress.className = 'gantt-plan-progress';
          progress.style.width = `${ratio}%`;
          bar.appendChild(progress);
        }

        if (widthPx >= 42) {
          const label = document.createElement('span');
          label.className = 'gantt-plan-label';
          label.textContent = `${ratio}%`;
          bar.appendChild(label);
        }

        bindIssueTooltip(bar, item);
        bar.addEventListener('click', () => navigateToIssue(item.id));
        bar.addEventListener('keydown', (e) => {
          if (e.key === 'Enter' || e.key === ' ') {
            e.preventDefault();
            navigateToIssue(item.id);
          }
        });
        trackCell.appendChild(bar);
        return;
      }

      // 片側のみ設定（または万一の前後逆転データ時の安全フォールバック）は単日マーカーを描画
      const markerDate = start || due;
      const idx = diffDays(viewStart, markerDate);
      if (idx < 0 || idx >= totalDays) {
        return;
      }
      const marker = document.createElement('div');
      marker.className = 'gantt-plan-marker';
      if (!start && due) {
        marker.classList.add('due-only');
      }
      if (item.closed) {
        marker.classList.add('is-closed');
      } else if (item.delayed) {
        marker.classList.add('is-delayed');
      }
      marker.tabIndex = 0;
      marker.setAttribute('role', 'link');
      marker.style.left = `${idx * dayWidth + Math.max(0, Math.floor((dayWidth - 14) / 2))}px`;
      bindIssueTooltip(marker, item);
      marker.addEventListener('click', () => navigateToIssue(item.id));
      marker.addEventListener('keydown', (e) => {
        if (e.key === 'Enter' || e.key === ' ') {
          e.preventDefault();
          navigateToIssue(item.id);
        }
      });
      trackCell.appendChild(marker);
    }

    function renderActualElement(trackCell, item, today, viewStart, totalDays, dayWidth) {
      const aStart = parseIsoDate(item.actualStartDate);
      const aEnd = parseIsoDate(item.actualEndDate);
      if (!aStart && !aEnd) {
        return;
      }

      if (aStart && aEnd && aStart <= aEnd) {
        appendActualBar(trackCell, item, aStart, aEnd, false, viewStart, totalDays, dayWidth);
        return;
      }
      if (aStart && !aEnd && !item.closed) {
        const ongoingEnd = aStart > today ? aStart : today;
        appendActualBar(trackCell, item, aStart, ongoingEnd, true, viewStart, totalDays, dayWidth);
        return;
      }

      const markerDate = aStart || aEnd;
      const idx = diffDays(viewStart, markerDate);
      if (idx < 0 || idx >= totalDays) {
        return;
      }
      const marker = document.createElement('div');
      marker.className = 'gantt-actual-marker';
      marker.style.left = `${idx * dayWidth + Math.max(0, Math.floor((dayWidth - 10) / 2))}px`;
      bindIssueTooltip(marker, item);
      marker.addEventListener('click', () => navigateToIssue(item.id));
      trackCell.appendChild(marker);
    }

    function appendActualBar(
      trackCell,
      item,
      startDate,
      endDate,
      ongoing,
      viewStart,
      totalDays,
      dayWidth
    ) {
      const startIdx = diffDays(viewStart, startDate);
      const endIdx = diffDays(viewStart, endDate);
      if (endIdx < 0 || startIdx >= totalDays) {
        return;
      }
      const bar = document.createElement('div');
      bar.className = 'gantt-actual-bar';
      if (ongoing) {
        bar.classList.add('ongoing');
      }
      bar.style.left = `${startIdx * dayWidth}px`;
      bar.style.width = `${Math.max(dayWidth, (endIdx - startIdx + 1) * dayWidth)}px`;
      bindIssueTooltip(bar, item);
      bar.addEventListener('click', () => navigateToIssue(item.id));
      trackCell.appendChild(bar);
    }

    function scrollToToday() {
      if (todayDate < state.viewStart || todayDate > state.viewEnd) {
        const cfg = SCALE_CONFIG[state.scale] || SCALE_CONFIG.day;
        state.viewStart = addMonths(todayDate, -cfg.shiftMonths);
        state.viewEnd = addMonths(todayDate, cfg.shiftMonths);
        render();
      }
      const cfg = SCALE_CONFIG[state.scale] || SCALE_CONFIG.day;
      const todayOffset = diffDays(state.viewStart, todayDate);
      const targetLeft = todayOffset * cfg.dayWidth - Math.floor(scrollContainer.clientWidth * 0.25);
      scrollContainer.scrollLeft = Math.max(0, targetLeft);
    }

    // イベント登録：粒度切替
    document.querySelectorAll('.gantt-scale-btn').forEach((btn) => {
      btn.addEventListener('click', () => {
        const nextScale = btn.dataset.scale;
        if (!nextScale || !SCALE_CONFIG[nextScale] || state.scale === nextScale) {
          return;
        }
        state.scale = nextScale;
        document.querySelectorAll('.gantt-scale-btn').forEach((b) => {
          b.classList.toggle('active', b.dataset.scale === nextScale);
        });
        render();
      });
    });

    // イベント登録：期間移動
    const prevBtn = document.getElementById('gantt-prev-btn');
    const nextBtn = document.getElementById('gantt-next-btn');
    const todayBtn = document.getElementById('gantt-today-btn');

    if (prevBtn) {
      prevBtn.addEventListener('click', () => {
        const shift = (SCALE_CONFIG[state.scale] || SCALE_CONFIG.day).shiftMonths;
        state.viewStart = addMonths(state.viewStart, -shift);
        state.viewEnd = addMonths(state.viewEnd, -shift);
        render();
      });
    }
    if (nextBtn) {
      nextBtn.addEventListener('click', () => {
        const shift = (SCALE_CONFIG[state.scale] || SCALE_CONFIG.day).shiftMonths;
        state.viewStart = addMonths(state.viewStart, shift);
        state.viewEnd = addMonths(state.viewEnd, shift);
        render();
      });
    }
    if (todayBtn) {
      todayBtn.addEventListener('click', scrollToToday);
    }

    // イベント登録：実績バー ON/OFF
    if (showActualCheckbox) {
      showActualCheckbox.addEventListener('change', () => {
        state.showActual = showActualCheckbox.checked;
        render();
      });
    }

    // イベント登録：イナズマ線 ON/OFF および任意基準日変更
    if (showProgressLineCheckbox) {
      showProgressLineCheckbox.addEventListener('change', () => {
        state.showProgressLine = showProgressLineCheckbox.checked;
        if (progressLineDateInput) {
          progressLineDateInput.disabled = !state.showProgressLine;
        }
        render();
      });
    }
    if (progressLineDateInput) {
      progressLineDateInput.addEventListener('change', () => {
        const parsed = parseIsoDate(progressLineDateInput.value);
        state.progressLineDate = parsed || todayDate;
        if (!parsed) {
          progressLineDateInput.value = formatIsoDate(todayDate);
        }
        if (state.showProgressLine) {
          render();
        }
      });
    }

    // 初期描画
    render();
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', init);
  } else {
    init();
  }
})();
