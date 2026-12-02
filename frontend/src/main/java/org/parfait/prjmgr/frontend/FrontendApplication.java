package org.parfait.prjmgr.frontend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** プロジェクト管理システム フロントエンドアプリケーションのエントリーポイント。 */
@SpringBootApplication
public class FrontendApplication {

  /**
   * フロントエンドの Spring Boot アプリケーションを起動します。
   *
   * @param args コマンドライン引数
   */
  public static void main(String[] args) {
    SpringApplication.run(FrontendApplication.class, args);
  }
}
