# Research: チケットの親チケット・バージョン・関連チケット指定におけるプロジェクト認可チェック強化

**Feature**: `017-issue-cross-project-authz`  
**Date**: 2026-12-16

## 1. 親チケット（`parentId`）の認可チェック配置とタイミング

- **Decision**: 以下の全 4 経路で、`parentId` が新規設定または別の親へ変更されるタイミングで、親チケット所属プロジェクトに対する `authorizationService.requireProjectPermission(parent.getProject().getId(), operatorUserId, "ISSUE_EDIT")` を実行する。
  1. `IssueService.createIssue`: `request.parentId() != null` 時
  2. `IssueService.updateIssue`: `request.parentId() != null && !request.parentId().equals(oldParentId)` 時
  3. `IssueTemplateService.bulkCreateIssues`: `request.parentId() != null` 時（全件作成ループの前）
  4. `IssueBulkCsvService.importIssues`: 新規行で `parent != null` 時、および UPSERT 更新行で `parent != null && !parent.getId().equals(oldParentId)` 時（検証ループ内で即座に `AccessDeniedException` を送出し全件ロールバック）
- **Rationale**:
  - `AuthorizationService.requireProjectPermission` はシステム管理者を自動許可し、非メンバーまたは `ISSUE_EDIT` 非保持者には汎用メッセージで `AccessDeniedException`（`403 Forbidden`）を返すため、非公開プロジェクト名・親チケット題名の情報漏洩（FR-005）を構造的に防止できる。
  - 更新時に `oldParentId` と一致する（既存親を維持する）ケースでは親プロジェクト権限を再要求しないことで、管理者が正規に設定済みのプロジェクト横断親子チケットにおける子側メンバーの通常作業（進捗率更新等）を妨げない。
- **Alternatives considered**:
  - `IssueRollupService` 内で権限チェックする案 → ロールアップ直前に例外を投げると、既に `IssueService` 側で `saveAndFlush` や履歴作成が走った後になり責務も曖昧になるため、各入口の事前認可チェックとして実施するのが適切。

## 2. 対象バージョン（`versionId`）の所属プロジェクト一致検証

- **Decision**: `IssueService.applyIssueFields` で `request.versionId() != null` の場合に `version.getProject().getId().equals(project.getId())` を検証し、不一致時は `IllegalArgumentException("指定されたバージョンは対象プロジェクトに属していません")`（`400 Bad Request`）を送出する。
- **Rationale**:
  - `IssueTemplateService.bulkCreateIssues` および `IssueBulkCsvService.bulkEditIssues` / `importIssues` と完全に同一のエラー種別・メッセージ体系に統一でき、プロジェクト移動を伴う `updateIssue` でも移動先 `project` との整合が自動的に検証される。
  - データ整合性制約のためシステム管理者にも一律適用する。
- **Alternatives considered**:
  - `createIssue` と `updateIssue` に個別にチェックを書く案 → `applyIssueFields` に 1 箇所集約することで重複と漏れを防止。

## 3. 関連チケット追加（`addRelation`）の関連先閲覧権限検証

- **Decision**: `IssueService.addRelation` において、既存の関連元 `from` に対する `ISSUE_EDIT` チェックに加え、関連先 `to` に対して `authorizationService.requireProjectView(to.getProject(), operatorUserId)` を実行する。
- **Rationale**:
  - 公開プロジェクト・参加プロジェクト・システム管理者は閲覧権限を持つため通常の関連付けはそのまま維持しつつ、閲覧権限のない非公開プロジェクトのチケットへの勝手な関連付けおよび存在確認を `403 Forbidden` で防止できる。
- **Alternatives considered**:
  - 関連先にも `ISSUE_EDIT` を要求する案 → Q2: A の確定仕様（閲覧権限で足りる）に反するため不採用。
