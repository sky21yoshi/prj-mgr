# Implementation Plan: マイページの充実（担当・ウォッチ・期限間近チケット）

**Branch**: `022-mypage-dashboard` | **Date**: 2026-12-22 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/022-mypage-dashboard/spec.md`

## Summary

トップページ（`/`：マイページ／ダッシュボード）を実用的な個人ワークベンチへ拡張する。
バックエンドに専用集約 REST API `GET /api/mypage`（`MyPageController` / `MyPageService`）を新設し、ログインユーザーが閲覧権限を持つプロジェクトの未クローズチケットから、上部サマリー件数（担当・期限超過・期限間近［7 日以内］・ウォッチ中）と 3 つのチケット一覧（担当［個人＋所属グループ］、期限超過・期限間近［関与分の重複排除］、ウォッチ中、各最大 10 件）を JST 基準日とともに 1 回のリクエストで返却する。
フロントエンドでは `HomeController` と `templates/index.html`・`style.css` を拡張し、ログイン時に上部サマリーカードと 3 つのウィジェットカード（緊急度ラベル、グループ担当バッジ、遅延強調、「すべて見る」導線）を表示しつつ、既存のプロジェクト一覧・最近のチケット・未ログイン時表示の後方互換を完全に維持する。

## Technical Context

**Language/Version**: Java 21（`backend` / `frontend`）  
**Primary Dependencies**: Spring Boot 3（Web / Data JPA / Security / Thymeleaf / RestClient）、Jackson  
**Storage**: PostgreSQL 18（既存テーブルの読み取りのみ。新規テーブル・カラム追加・DDL/DML 変更なし。テスト時は H2 インメモリ DB）  
**Testing**: JUnit 5、Spring Boot Test（MockMvc）、Checkstyle（`mvn checkstyle:check`）、Spotless（`mvn spotless:check`）  
**Target Platform**: Linux コンテナ（Docker Compose）およびデスクトップ Web ブラウザ  
**Project Type**: 2 モジュール構成の Web アプリケーション（`backend` REST API + `frontend` Thymeleaf SSR Web UI）  
**Performance Goals**: 100 件以上のチケットが存在する環境でログイン済みマイページ初期表示が 2 秒以内（SC-004）  
**Constraints**: Bearer JWT 認証および非公開プロジェクト閲覧権限の厳格適用（メンバー除外済み非公開チケット完全除外）、JST（`Asia/Tokyo`）基準日、既存未ログイン表示・初回管理者案内との完全後方互換  
**Scale/Scope**: 新規 REST エンドポイント 1 件（`GET /api/mypage`）、既存トップ画面（`/`）の拡張、関連設計ドキュメント同期更新

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原則 | 適合性 | 確認内容（Phase 0 事前 / Phase 1 設計後） |
| :--- | :---: | :--- |
| **I. バックエンド・フロントエンド分離と REST API 契約** | PASS | `frontend` は `BackendApiClient.getMyPage(token)` 経由で `GET /api/mypage`（JSON/UTF-8、Bearer JWT 必須）を呼び出す。`docs/03_interface.md`・`docs/04_display.md`・`docs/screens/SCR-01_dashboard.md` 等を同期更新する。 |
| **II. コーディング規約と日本語ドキュメント** | PASS | Google Java Style Guide（2 スペース・K&R・120 文字・ワイルドカード import 禁止）および日本語 Javadoc・設計ドキュメントを遵守する。 |
| **III. テスト・品質ゲートの遵守** | PASS | `MyPageServiceTest`・`MyPageControllerIntegrationTest`・`HomeControllerTest` を追加・更新し、`mvn test checkstyle:check spotless:check` を全件パスさせる。 |
| **IV. データベース整合性とマイグレーション規律** | PASS | 既存テーブルの読み取り専用であり、スキーマ変更・破壊的操作は発生しない。 |
| **V. 最小変更・既存資産の再利用・セキュリティ衛生** | PASS | `AuthorizationService`・既存リポジトリ・既存 `HomeController` と `index.html` の構造を再利用し、閲覧権限のない非公開プロジェクトのチケットを厳格に除外する。 |

**Post-Design Gate Result**: 全 5 原則 PASS（違反なし）。

## Project Structure

### Documentation (this feature)

```text
specs/022-mypage-dashboard/
├── plan.md              # 本実装計画書
├── research.md          # Phase 0 技術調査・設計判断
├── data-model.md        # Phase 1 DTO・業務ルール・導出ロジック定義
├── quickstart.md        # Phase 1 検証・動作確認ガイド
├── contracts/
│   ├── mypage-api.md    # GET /api/mypage REST API 契約
│   └── mypage-ui.md     # GET / マイページ UI 拡張契約
└── tasks.md             # Phase 2 タスク分解（/speckit-tasks で生成）
```

### Source Code (repository root)

```text
backend/
└── src/
    ├── main/java/org/parfait/prjmgr/backend/
    │   ├── controller/
    │   │   └── MyPageController.java                 # 新規: GET /api/mypage
    │   ├── dto/
    │   │   ├── MyPageIssueItem.java                  # 新規: マイページチケット行 DTO
    │   │   └── MyPageResponse.java                   # 新規: マイページ集約レスポンス DTO
    │   ├── repository/
    │   │   ├── IssueWatcherRepository.java           # 更新: findByIdUserId 追加
    │   │   └── UserGroupMemberRepository.java        # 確認・必要に応じ findByIdUserId 追加
    │   └── service/
    │       └── MyPageService.java                    # 新規: 権限検証・担当/ウォッチ/期限間近集計・JST Clock 注入
    └── test/java/org/parfait/prjmgr/backend/
        ├── controller/
        │   └── MyPageControllerIntegrationTest.java  # 新規: 認可・非公開除外・グループ担当・ウォッチ・重複排除統合テスト
        └── service/
            └── MyPageServiceTest.java                # 新規: JST境界（昨日/当日/7日後/8日後）・ソート・10件上限・100件性能テスト

frontend/
└── src/
    ├── main/
    │   ├── java/org/parfait/prjmgr/frontend/
    │   │   ├── client/
    │   │   │   └── BackendApiClient.java             # 更新: getMyPage(token) メソッド追加
    │   │   ├── controller/
    │   │   │   └── HomeController.java               # 更新: ログイン時に myPage モデル属性を設定
    │   │   └── dto/
    │   │       └── ApiDtos.java                      # 更新: MyPageResponseDto / MyPageIssueItemDto 追加
    │   └── resources/
    │       ├── static/css/
    │       │   └── style.css                         # 更新: サマリーカード・緊急度バッジ・遅延強調スタイル追加
    │       └── templates/
    │           └── index.html                        # 更新: 上部サマリー＋期限間近・担当・ウォッチ中カード追加（既存カード維持）
    └── test/java/org/parfait/prjmgr/frontend/
        └── controller/
            └── HomeControllerTest.java               # 更新: 未ログイン互換・ログイン時マイページ表示・401フォールバックテスト追加

docs/
├── 03_interface.md                                   # 更新: GET /api/mypage 仕様追記
├── 04_display.md                                     # 更新: ダッシュボード（マイページ）構成更新
├── 11_use_manual.md                                  # 更新: マイページ利用手順更新
├── 99_implement.md                                   # 更新: マイページの実装状況更新
└── screens/
    └── SCR-01_dashboard.md                           # 更新: ダッシュボード詳細設計書更新
```

**Structure Decision**: 既存の 2 モジュール構成（`backend/` + `frontend/`）を維持し、マイページ集約専用の `MyPageController` / `MyPageService` / DTO を追加して `HomeController` と `index.html` から利用する。DB スキーマ変更は不要。

## Complexity Tracking

> Constitution Check の違反は 0 件のため、特記すべき例外事項はありません。
