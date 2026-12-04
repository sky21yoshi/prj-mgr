---
description: "Task list for 繝√こ繝・ヨ繝・Φ繝励Ξ繝ｼ繝医・謾ｹ蝟・(006-issue-template-improvements)"
---

# Tasks: 繝√こ繝・ヨ繝・Φ繝励Ξ繝ｼ繝医・謾ｹ蝟・
**Input**: Design documents from `/specs/006-issue-template-improvements/`
**Prerequisites**: [plan.md](file:///c:/repos/prj-mgr/specs/006-issue-template-improvements/plan.md), [spec.md](file:///c:/repos/prj-mgr/specs/006-issue-template-improvements/spec.md), [research.md](file:///c:/repos/prj-mgr/specs/006-issue-template-improvements/research.md), [data-model.md](file:///c:/repos/prj-mgr/specs/006-issue-template-improvements/data-model.md), [contracts/issue-template-api.md](file:///c:/repos/prj-mgr/specs/006-issue-template-improvements/contracts/issue-template-api.md)

**Organization**: 繝ｦ繝ｼ繧ｶ繝ｼ繧ｹ繝医・繝ｪ繝ｼ蜊倅ｽ搾ｼ・1 竊・P2・峨↓迢ｬ遶九＠縺ｦ螳溯｣・・讀懆ｨｼ縺ｧ縺阪ｋ繧医≧蛻・牡縺励※縺・∪縺吶・
## Format: `[ID] [P?] [Story] Description`

- **[P]**: 蛻･繝輔ぃ繧､繝ｫ縺九▽譛ｪ螳御ｺ・ち繧ｹ繧ｯ縺ｸ縺ｮ萓晏ｭ倥′縺ｪ縺丈ｸｦ蛻怜ｮ溯｡悟庄閭ｽ
- **[Story]**: 蟇ｾ蠢懊☆繧九Θ繝ｼ繧ｶ繝ｼ繧ｹ繝医・繝ｪ繝ｼ・・US1`縲彖US4`・・
---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: 譌｢蟄倥・繝ｭ繧ｸ繧ｧ繧ｯ繝医・繝薙Ν繝峨・繝・せ繝育憾諷九ｒ遒ｺ隱阪＠縲∝ｮ溯｣・ｺ門ｙ繧呈紛縺医ｋ

- [x] T001 Verify baseline build and test execution for backend and frontend via `mvn -f backend/pom.xml test` and `mvn -f frontend/pom.xml test`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: 荳諡ｬ襍ｷ逾ｨ諡｡蠑ｵ・域・邏ｰ繧ｪ繝ｼ繝舌・繝ｩ繧､繝峨・隕ｪ蟄舌そ繝・ヨ繝ｻ螟画焚繝槭ャ繝暦ｼ峨・縺溘ａ縺ｮ蜈ｱ騾・DTO 繧呈紛蛯吶☆繧・
**笞・・CRITICAL**: US1繝ｻUS2 縺ｮ螳溯｣・燕縺ｫ譛ｬ繝輔ぉ繝ｼ繧ｺ繧貞ｮ御ｺ・☆繧九％縺ｨ

- [x] T002 [P] Create `BulkIssueItemOverride` DTO in `backend/src/main/java/org/parfait/prjmgr/backend/dto/BulkIssueItemOverride.java` (`data-model.md`: `BulkIssueItemOverride.templateItemId` `@NotNull`, `included`, `subject`, `assigneeId`, `estimatedHours`)
- [x] T003 Extend `BulkIssueCreateRequest` in `backend/src/main/java/org/parfait/prjmgr/backend/dto/BulkIssueCreateRequest.java` (`data-model.md`: `BulkIssueCreateRequest.projectId` `@NotNull`, `versionId`, `assigneeId`, `assigneeGroupId`, `parentId`, `createParentChildSet`, `variables`, `items`)
- [x] T004 [P] Add `BulkIssueItemOverride` and extend `BulkIssueCreateRequest` in `frontend/src/main/java/org/parfait/prjmgr/frontend/dto/ApiDtos.java` (`data-model.md`: `BulkIssueCreateRequest` / `BulkIssueItemOverride`)

**Checkpoint**: 蜈ｱ騾・DTO 縺梧純縺・∝推繝ｦ繝ｼ繧ｶ繝ｼ繧ｹ繝医・繝ｪ繝ｼ縺ｮ螳溯｣・ｒ髢句ｧ九〒縺阪ｋ迥ｶ諷・
---

## Phase 3: User Story 1 - 荳諡ｬ襍ｷ逾ｨ譎ゅ・譏守ｴｰ繝励Ξ繝薙Η繝ｼ繝ｻ蛟句挨隱ｿ謨ｴ縺ｨ隕ｪ蟄舌そ繝・ヨ襍ｷ逾ｨ (Priority: P1) 識 MVP

**Goal**: 荳諡ｬ襍ｷ逾ｨ逕ｻ髱｢縺ｧ驕ｸ謚槭ユ繝ｳ繝励Ξ繝ｼ繝医・譏守ｴｰ繝励Ξ繝薙Η繝ｼ繧定｡ｨ遉ｺ縺励∵・邏ｰ蜊倅ｽ阪・繝√ぉ繝・け ON/OFF繝ｻ鬘悟錐/諡・ｽ楢・莠亥ｮ壼ｷ･謨ｰ縺ｮ蛟句挨荳頑嶌縺阪・隕ｪ蟄舌そ繝・ヨ蜷梧凾襍ｷ逾ｨ繧貞ｮ溯｡後〒縺阪ｋ繧医≧縺ｫ縺吶ｋ

**Independent Test**: 隍・焚譏守ｴｰ繧呈戟縺､繝・Φ繝励Ξ繝ｼ繝医ｒ驕ｸ謚槭＠縲・陦後・繝√ぉ繝・け繧貞､悶＠縺ｦ蛻･陦後・鬘悟錐繝ｻ諡・ｽ楢・・莠亥ｮ壼ｷ･謨ｰ繧貞､画峩縺励√・莉ｶ逶ｮ繧定ｦｪ縲・莉ｶ逶ｮ莉･髯阪ｒ蟄舌阪ｒ譛牙柑縺ｫ縺励※螳溯｡後＠縺溘→縺阪√メ繧ｧ繝・け貂医∩譏守ｴｰ縺ｮ縺ｿ縺御ｸ頑嶌縺榊・螳ｹ縺九▽隕ｪ蟄宣未菫ゆｻ倥″縺ｧ菴懈・縺輔ｌ繧九％縺ｨ

### Implementation for User Story 1

- [x] T005 [US1] Extend `bulkCreateIssues` in `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueTemplateService.java` to support `items` filtering/validation (error on 0 selected or invalid `templateItemId`), per-item `subject`/`assigneeId`/`estimatedHours` overrides, `createParentChildSet` parent chaining (with `request.parentId()` on 1st item), and backward compatibility when `items` is null
- [x] T006 [US1] Extend `bulkCreate` in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java` to bind `createParentChildSet` and per-row override parameters (`itemTemplateItemId`, `itemIncludedId`, `itemSubject`, `itemAssigneeId`, `itemEstimatedHours`) into `BulkIssueCreateRequest`
- [x] T007 [US1] Update `frontend/src/main/resources/templates/issues/bulk-form.html` to render the itemized preview table (ON/OFF checkbox, tracker/status/priority badges, editable `subject`, `assigneeId`, `estimatedHours`, description preview) and the `createParentChildSet` checkbox

### Tests for User Story 1

- [x] T008 [P] [US1] Add backend integration tests in `backend/src/test/java/org/parfait/prjmgr/backend/controller/IssueTemplateBulkImprovementTest.java` covering item skip, per-item override, 0-item error, invalid `templateItemId` error, `createParentChildSet` (standalone & with `parentId`), and legacy null-`items` compatibility
- [x] T009 [P] [US1] Add frontend controller tests in `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueTemplateUxControllerTest.java` verifying `/issues/bulk-new` POST binding for overrides and `createParentChildSet`

**Checkpoint**: US1・井ｸ諡ｬ襍ｷ逾ｨ繝励Ξ繝薙Η繝ｼ繝ｻ蛟句挨隱ｿ謨ｴ繝ｻ隕ｪ蟄舌そ繝・ヨ襍ｷ逾ｨ・峨′迢ｬ遶九＠縺ｦ蜍穂ｽ懊・繝・せ繝亥庄閭ｽ

---

## Phase 4: User Story 2 - 螟画焚・医・繝ｬ繝ｼ繧ｹ繝帙Ν繝繝ｼ・峨↓繧医ｋ荳諡ｬ螻暮幕 (Priority: P1)

**Goal**: 鬘悟錐繝ｻ隱ｬ譏主・縺ｮ `{{螟画焚蜷閤}` 繧定・蜍墓､懷・縺励∬ｵｷ逾ｨ逕ｻ髱｢縺ｧ1蝗槫・蜉帙☆繧九□縺代〒蜈ｨ譏守ｴｰ縺ｸ荳諡ｬ螻暮幕縺ｧ縺阪ｋ繧医≧縺ｫ縺吶ｋ・域悴蜈･蜉帛､画焚縺ｯ遨ｺ譁・ｭ・`""` 縺ｫ鄂ｮ謠幢ｼ・
**Independent Test**: `{{讖溯・蜷閤}` 繧・`{{蟇ｾ雎｡譌･}}` 繧貞性繧繝・Φ繝励Ξ繝ｼ繝医〒 `讖溯・蜷港 縺ｮ縺ｿ蜈･蜉帙・`蟇ｾ雎｡譌･` 譛ｪ蜈･蜉帙・縺ｾ縺ｾ荳諡ｬ襍ｷ逾ｨ縺励◆縺ｨ縺阪∝・譏守ｴｰ縺ｧ `讖溯・蜷港 縺悟ｱ暮幕縺輔ｌ `蟇ｾ雎｡譌･` 縺檎ｩｺ譁・ｭ励↓鄂ｮ謠帙＆繧後ｋ縺薙→

### Implementation for User Story 2

- [x] T010 [US2] Add `{{螟画焚蜷閤}` placeholder replacement helper and empty-subject post-substitution validation in `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueTemplateService.java` (replacing missing/null variables with `""`)
- [x] T011 [US2] Extend `bulkCreate` in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java` to bind `varName` / `varValue` request parameters into `BulkIssueCreateRequest.variables`
- [x] T012 [US2] Update `frontend/src/main/resources/templates/issues/bulk-form.html` to detect unique `{{螟画焚蜷閤}` placeholders from template items, render variable input fields, and live-expand values into preview subjects/descriptions (preserving manually edited row subjects unless re-applied)

### Tests for User Story 2

- [x] T013 [P] [US2] Add variable expansion tests in `backend/src/test/java/org/parfait/prjmgr/backend/controller/IssueTemplateBulkImprovementTest.java` covering multi-occurrence substitution, unprovided variable replacement with `""`, and blank post-substitution subject rejection

**Checkpoint**: US1繝ｻUS2 縺ｮ蜿梧婿縺檎峡遶九＠縺ｦ蜍穂ｽ懊・繝・せ繝亥庄閭ｽ

---

## Phase 5: User Story 3 - 騾壼ｸｸ縺ｮ譁ｰ隕上メ繧ｱ繝・ヨ襍ｷ逾ｨ逕ｻ髱｢縺九ｉ縺ｮ繝・Φ繝励Ξ繝ｼ繝磯←逕ｨ (Priority: P2)

**Goal**: 騾壼ｸｸ縺ｮ譁ｰ隕上メ繧ｱ繝・ヨ襍ｷ逾ｨ逕ｻ髱｢・・/issues/new`・峨・荳企Κ縺ｫ縲後ユ繝ｳ繝励Ξ繝ｼ繝医°繧牙・蜉帙阪そ繝ｬ繧ｯ繝医・繝・け繧ｹ繧定ｨｭ縺代・∈謚樊凾縺ｫ蜈磯ｭ・・莉ｶ逶ｮ・画・邏ｰ縺ｮ蜀・ｮｹ縺翫ｈ縺ｳ螟画焚螻暮幕繧偵ヵ繧ｩ繝ｼ繝縺ｸ閾ｪ蜍暮←逕ｨ縺ｧ縺阪ｋ繧医≧縺ｫ縺吶ｋ

**Independent Test**: `/issues/new` 縺ｧ繝・Φ繝励Ξ繝ｼ繝医ｒ驕ｸ謚槭☆繧九→繝医Λ繝・き繝ｼ繝ｻ繧ｹ繝・・繧ｿ繧ｹ繝ｻ蜆ｪ蜈亥ｺｦ繝ｻ鬘悟錐繝ｻ隱ｬ譏弱・莠亥ｮ壼ｷ･謨ｰ縺ｫ蜈磯ｭ譏守ｴｰ縺ｮ蛟､縺瑚・蜍輔そ繝・ヨ縺輔ｌ縲∝､画焚蜈･蜉帛ｾ後↓縺昴・縺ｾ縺ｾ 1 莉ｶ縺ｮ繝√こ繝・ヨ繧定ｵｷ逾ｨ縺ｧ縺阪ｋ縺薙→

### Implementation for User Story 3

- [x] T014 [US3] Update `newForm` in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java` to load active templates for the selected project via `apiClient.listIssueTemplates(token, selectedProjectId, true)` into the model
- [x] T015 [US3] Update `frontend/src/main/resources/templates/issues/form.html` to add the "繝・Φ繝励Ξ繝ｼ繝医°繧牙・蜉・ selector at the top of the new-issue form, apply the 1st template item's fields (`trackerId`, `statusId`, `priorityId`, `subject`, `description`, `estimatedHours`), support `{{螟画焚蜷閤}` live expansion (missing -> `""`), and reload templates on project change

### Tests for User Story 3

- [x] T016 [P] [US3] Add tests in `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueTemplateUxControllerTest.java` verifying `/issues/new` renders available templates in the model

**Checkpoint**: US3 縺檎峡遶九＠縺ｦ蜍穂ｽ懊・繝・せ繝亥庄閭ｽ

---

## Phase 6: User Story 4 - 繝・Φ繝励Ξ繝ｼ繝育匳骭ｲ繝ｻ邱ｨ髮・凾縺ｮ隍・焚陦瑚ｪｬ譏弱・荳ｦ縺ｳ譖ｿ縺医・隍・｣ｽ (Priority: P2)

**Goal**: 繝・Φ繝励Ξ繝ｼ繝育匳骭ｲ繝ｻ邱ｨ髮・判髱｢縺ｧ隍・焚陦後・隱ｬ譏主・蜉帙→譏守ｴｰ陦後・荳贋ｸ倶ｸｦ縺ｳ譖ｿ縺医ｒ蜿ｯ閭ｽ縺ｫ縺励√ユ繝ｳ繝励Ξ繝ｼ繝井ｸ隕ｧ逕ｻ髱｢縺九ｉ譌｢蟄倥ユ繝ｳ繝励Ξ繝ｼ繝医ｒ縲瑚､・｣ｽ縺励※譁ｰ隕丈ｽ懈・縲阪〒縺阪ｋ繧医≧縺ｫ縺吶ｋ

**Independent Test**: 繝・Φ繝励Ξ繝ｼ繝育ｷｨ髮・判髱｢縺ｧ謾ｹ陦悟・繧願ｪｬ譏弱→荳贋ｸ狗ｧｻ蜍輔↓繧医ｋ鬆・ｺ丞､画峩縺御ｿ晏ｭ倥〒縺阪∽ｸ隕ｧ逕ｻ髱｢縺ｮ縲瑚､・｣ｽ縺励※譁ｰ隕丈ｽ懈・縲阪°繧牙・繝・Φ繝励Ξ繝ｼ繝亥・螳ｹ繧貞ｼ輔″邯吶＞縺譁ｰ隕丈ｽ懈・逕ｻ髱｢縺碁幕縺代ｋ縺薙→

### Implementation for User Story 4

- [x] T017 [P] [US4] Update `frontend/src/main/resources/templates/issue-templates/form.html` to change item `itemDescription` input to `<textarea rows="2">` and add per-row move-up (`竊疏) / move-down (`竊伝) buttons with boundary disable/no-op behavior
- [x] T018 [P] [US4] Update `frontend/src/main/resources/templates/issue-templates/list.html` to add a "隍・｣ｽ縺励※譁ｰ隕丈ｽ懈・" link (`GET /issue-templates/new?copyFrom={id}`) on each template row
- [x] T019 [US4] Update `newForm` in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueTemplateController.java` to accept `@RequestParam(required = false) Long copyFrom`, prefill name with `" (繧ｳ繝斐・)"`, copy description/active/items as a new form (`templateId` null), and fall back `selectedProjectId` for non-admin users copying a global template

### Tests for User Story 4

- [x] T020 [P] [US4] Add tests in `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueTemplateUxControllerTest.java` verifying `GET /issue-templates/new?copyFrom={id}` prefill behavior and non-admin global-template copy project fallback

**Checkpoint**: 蜈ｨ 4 縺､縺ｮ繝ｦ繝ｼ繧ｶ繝ｼ繧ｹ繝医・繝ｪ繝ｼ・・S1縲弑S4・峨′迢ｬ遶九＠縺ｦ蜍穂ｽ懊・讀懆ｨｼ蜿ｯ閭ｽ

---

## Phase 7: Polish, Docs Sync & Cross-Cutting Concerns

**Purpose**: 險ｭ險医ラ繧ｭ繝･繝｡繝ｳ繝医・蜷梧悄縺ｨ譛邨ゅン繝ｫ繝峨・繝・せ繝医・Lint 讀懆ｨｼ繧定｡後≧

- [x] T021 [P] Sync project documentation (`docs/01_overview.md`, `docs/03_interface.md`, `docs/04_display.md`, `docs/05_uml.md`, `docs/11_use_manual.md`, `docs/99_implement.md`) per `AGENTS.md`
- [x] T022 Run backend formatting, tests, and static checks: `mvn -f backend/pom.xml spotless:apply test checkstyle:check spotless:check`
- [x] T023 Run frontend formatting, tests, and static checks: `mvn -f frontend/pom.xml spotless:apply test checkstyle:check spotless:check`

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)** 竊・**Foundational (Phase 2)** 竊・**US1 (Phase 3)** / **US2 (Phase 4)** / **US3 (Phase 5)** / **US4 (Phase 6)** 竊・**Polish (Phase 7)**
- **US1 (Phase 3)** 縺ｨ **US2 (Phase 4)** 縺ｯ縺ｨ繧ゅ↓ `BulkIssueCreateRequest` 縺ｨ `issues/bulk-form.html` / `IssueTemplateService.java` 繧呈桶縺・◆繧√ゞS1・・VP・牙ｮ御ｺ・ｾ後↓ US2 繧帝ｲ繧√ｋ縺ｨ繧ｳ繝ｳ繝輔Μ繧ｯ繝医↑縺丞ｮ溯｣・〒縺阪ｋ縲・- **US3 (Phase 5)** 縺ｨ **US4 (Phase 6)** 縺ｯ縺昴ｌ縺槭ｌ迢ｬ遶九＠縺溽判髱｢繝ｻ繧ｳ繝ｳ繝医Ο繝ｼ繝ｩ・・issues/form.html` 縺ｨ `issue-templates/**`・峨′荳ｭ蠢・・縺溘ａ縲￣hase 2 螳御ｺ・ｾ後↓ US1/US2 縺ｨ荳ｦ陦後∪縺溘・鬆・ｸ榊酔縺ｧ騾ｲ繧√ｉ繧後ｋ縲・
### Parallel Opportunities

- Phase 2: `T002` (Backend `BulkIssueItemOverride`) 縺ｨ `T004` (Frontend `ApiDtos`) 縺ｯ荳ｦ蛻怜ｮ溯｡悟庄閭ｽ縲・- Phase 3: `T008` (Backend test) 縺ｨ `T009` (Frontend test) 縺ｯ螳溯｣・ｾ後↓荳ｦ蛻怜ｮ溯｡悟庄閭ｽ縲・- Phase 6: `T017` (`issue-templates/form.html`) 縺ｨ `T018` (`issue-templates/list.html`) 縺ｯ荳ｦ蛻怜ｮ溯｡悟庄閭ｽ縲・- Phase 7: `T021` (Docs sync) 縺ｯ螳溯｣・ｮ御ｺ・ｾ後↓蜷・`mvn` 讀懆ｨｼ縺ｨ荳ｦ蛻励∪縺溘・蜈郁｡後〒螳滓命蜿ｯ閭ｽ縲・
---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Phase 1 (`T001`) + Phase 2 (`T002`縲彖T004`) 繧貞ｮ御ｺ・☆繧・2. Phase 3 (`T005`縲彖T009`) 繧貞ｮ御ｺ・＠縲∽ｸ諡ｬ襍ｷ逾ｨ縺ｮ繝励Ξ繝薙Η繝ｼ繝ｻ蛟句挨荳頑嶌縺阪・隕ｪ蟄舌そ繝・ヨ襍ｷ逾ｨ繧堤峡遶区､懆ｨｼ縺吶ｋ

### Incremental Delivery

1. MVP (US1) 竊・2. 螟画焚螻暮幕 (US2) 竊・3. 騾壼ｸｸ譁ｰ隕冗判髱｢繝・Φ繝励Ξ繝ｼ繝磯←逕ｨ (US3) 竊・4. 隍・焚陦瑚ｪｬ譏弱・荳ｦ縺ｳ譖ｿ縺医・隍・｣ｽ (US4) 竊・5. 繝峨く繝･繝｡繝ｳ繝亥酔譛溘・蜈ｨ菴薙ユ繧ｹ繝・Lint 讀懆ｨｼ
