package org.parfait.prjmgr.backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** プロジェクト管理システム バックエンドアプリケーションのエントリーポイント。 */
@SpringBootApplication
public class BackendApplication {

  /**
   * Spring Boot アプリケーションを起動します。
   *
   * @param args コマンドライン引数
   */
  public static void main(String[] args) {
    SpringApplication.run(BackendApplication.class, args);
  }
}
