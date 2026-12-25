# Quickstart & Validation Guide: 検索条件の保存と作業完了後の自動復元 (`029-persist-search-filters`)

**Date**: 2026-12-23
**Feature**: [spec.md](spec.md) | **Contracts**: [search-filter-persistence.md](contracts/search-filter-persistence.md)

## 1. 前提条件

- Java 21 / Maven が利用可能であること
- Backend API および DDL の変更は**不要**

## 2. 自動テスト・品質ゲート検証コマンド

### Frontend

```powershell
cd frontend
mvn clean test checkstyle:check spotless:check
```

- 確認ポイント:
  - `SearchFilterSessionStoreTest`（保存・復元・画面別分離・クリア・ログアウト連動）が全件パスすること
  - `IssueController`・`GanttController`・`CalendarController`・`KanbanController`・`ActivityController`・`TimeEntryController`・`IssueTemplateController`・`AdminHolidayController`・`RoadmapController` それぞれの保存・復元・リセット・明示指定優先・エラー時自動クリア・チケット一覧ページ番号自動補正がテストで検証されること
  - 既存テスト全件に回帰がないこと

## 3. 手動 E2E 検証シナリオ（アプリ起動時）

1. **チケット一覧（P1）**:
   - `/issues` でプロジェクト・ステータス・キーワードを指定して絞り込み、2 ページ目を開く。
   - チケット詳細を開いて編集または「一覧へ」で戻ると、同じ検索条件・ページ位置が復元されることを確認。
   - 一括編集完了後や削除後も検索条件が復元されることを確認。
   - 「リセット」をクリックすると初期条件（未クローズ・条件空）に戻り、再訪しても初期状態のままであることを確認。
2. **他 8 画面（P2）**:
   - 工数管理でプロジェクト・期間を絞り込んだ後に工数を登録／削除し、同じ絞り込み条件が維持されることを確認。
   - テンプレート一覧でプロジェクト絞り込み後に作成／編集／削除し、同じ条件が維持されることを確認。
   - 祝日管理で年を選択後に登録／削除し、選択年が維持されることを確認。
   - ガント・カレンダー・カンバン・活動・ロードマップで絞り込み後、別画面から戻っても条件が復元されることを確認。
3. **優先・分離（P3）**:
   - チケット一覧にプロジェクト A を保存した状態で、プロジェクト B の詳細から「チケット一覧」をクリックし、プロジェクト B が表示されることを確認。
   - ログアウト後に別ユーザーでログインし、前ユーザーの条件が一切残っていないことを確認。
