# Research: チケット一覧画面の担当グループ絞り込みフィルター

**Feature**: `001-issue-group-filter`
**Date**: 2026-12-03

## 1. 「未設定」絞り込みの API / 画面パラメータ表現

- **Decision**:
  - フロントエンドの一覧画面リクエスト（`GET /issues`）では、既存クエリパラメータ名と親和性の高い `assigneeGroupId`（文字列型：`""` = すべて、`"unassigned"` = 未設定、数値文字列 = 指定グループ ID）を単一セレクトボックスの選択値として受け取る。
  - バックエンドの REST API（`GET /api/issues`）では、既存の `Long assigneeGroupId` に加えて `Boolean unassignedGroup`（既定値 `false`）クエリパラメータを追加し、フロントエンド側で `"unassigned"` を `unassignedGroup=true`、数値文字列を `assigneeGroupId=<Long>` に変換して呼び出す。
- **Rationale**:
  - バックエンドの `GET /api/issues` において `assigneeGroupId` を `Long` 型のまま維持できるため、既存の REST API 利用者や統合テストに対する後方互換性を損なわない。
  - `0` や `-1` のようなマジックナンバーを ID として扱う設計に比べ、`Boolean unassignedGroup` を分離する方が API 仕様・OpenAPI/設計書（`docs/03_interface.md`）上の意図が明確で型安全である。
  - 画面側は 1 つのセレクトボックス（`<select name="assigneeGroupId">`）で「すべて」「未設定」「各グループ」を扱え、URL クエリ（`?assigneeGroupId=2` や `?assigneeGroupId=unassigned`）も直感的になる。
- **Alternatives considered**:
  - `assigneeGroupId=0` または `-1` を未設定の特殊値とする案 → ID 空間のマジックナンバーとなり可読性・保守性が低下するため不採用。
  - バックエンド `GET /api/issues` の `assigneeGroupId` 自体を `String` に変更する案 → 既存 API 契約の型変更となり、他の呼び出し元との互換性に影響するため不採用。

## 2. 不正なグループ識別子・複合指定時の振る舞い

- **Decision**:
  - フロントエンドの `IssueController` で `assigneeGroupId` が `"unassigned"` でも正の整数でもない不正文字列の場合は、例外で画面を停止させず `assigneeGroupId` を未指定扱いとするか、あるいは数値変換失敗時に 0 件相当・エラー回避の安全なフォールバックを行う（具体的には `unassignedGroup=false`・`assigneeGroupId=-1L` 等の存在しない ID として検索し 0 件表示、または安全なバリデーションメッセージ表示とする。仕様書 Edge Case「エラーで停止せず『該当するチケットはありません』として安全に 0 件表示」に合わせるなら存在しない ID 扱いで 0 件にするか、数値パース失敗時は検索結果 0 件を返す設計が最も一貫する）。
  - バックエンドの `IssueService.searchIssues` において、`Boolean.TRUE.equals(unassignedGroup)` の場合は `cb.isNull(root.get("assigneeGroup"))` を適用し、そうでなく `assigneeGroupId != null` の場合は既存の `cb.equal(root.get("assigneeGroup").get("id"), assigneeGroupId)` を適用する。
- **Rationale**:
  - 手動で URL クエリを書き換えた場合でも Spring MVC の型変換エラー（400 Bad Request 画面）で落ちず、Edge Case 要件どおり安全に一覧画面を表示できる。
  - `Specification<Issue>` への条件追加は既存の `searchIssues` パターンをそのまま踏襲でき、アクセス制御（公開プロジェクト／所属プロジェクト判定）や他の検索条件（`projectId`, `statusId`, `trackerId`, `priorityId`, `keyword`）と自然に AND 結合される。
- **Alternatives considered**:
  - `@RequestParam Long assigneeGroupId` のままにして Spring MVC の標準型変換に任せる案 → `"unassigned"` を受け取れず、不正値で 400 エラーになるため不採用。

## 3. グループ一覧取得とページネーション維持

- **Decision**:
  - フロントエンドの `IssueController.list` は既存の `BackendApiClient.listGroups(token)` を呼び出し、モデル属性 `groups` として `issues/list.html` に渡す。
  - `issues/list.html` のページネーションリンク（「前へ」「次へ」）の `th:href` に `assigneeGroupId=${assigneeGroupId}` を追加する。
- **Rationale**:
  - チケット作成・編集フォーム用に実装済みの `BackendApiClient.listGroups(token)`（`GET /api/groups`）を再利用できるため、新規エンドポイント追加や重複コードが不要（憲法 原則 V に準拠）。
  - ページネーションリンクへのパラメータ追加により、ページ遷移時の条件維持（FR-006 / SC-003）を確実に満たせる。
- **Alternatives considered**:
  - プロジェクト選択状態に応じてグループ一覧を動的に絞り込む案 → 仕様書 Assumptions で「システムに登録されている全グループを対象とする」と確定済みのため対象外。
