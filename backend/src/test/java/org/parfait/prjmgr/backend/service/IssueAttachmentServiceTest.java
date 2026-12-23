package org.parfait.prjmgr.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.parfait.prjmgr.backend.dto.IssueAttachmentResponse;
import org.parfait.prjmgr.backend.entity.Issue;
import org.parfait.prjmgr.backend.entity.IssueAttachment;
import org.parfait.prjmgr.backend.entity.IssueJournal;
import org.parfait.prjmgr.backend.entity.Project;
import org.parfait.prjmgr.backend.entity.User;
import org.parfait.prjmgr.backend.repository.IssueAttachmentRepository;
import org.parfait.prjmgr.backend.repository.IssueJournalRepository;
import org.parfait.prjmgr.backend.repository.IssueRepository;
import org.parfait.prjmgr.backend.repository.UserRepository;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

/** {@link IssueAttachmentService} の単体テスト。 */
@ExtendWith(MockitoExtension.class)
class IssueAttachmentServiceTest {

  @Mock private IssueRepository issueRepository;
  @Mock private IssueAttachmentRepository issueAttachmentRepository;
  @Mock private IssueJournalRepository issueJournalRepository;
  @Mock private UserRepository userRepository;
  @Mock private AuthorizationService authorizationService;

  private IssueAttachmentService service;
  private Project project;
  private Issue issue;
  private User user;

  @BeforeEach
  void setUp() {
    service =
        new IssueAttachmentService(
            issueRepository,
            issueAttachmentRepository,
            issueJournalRepository,
            userRepository,
            authorizationService);

    project = new Project();
    ReflectionTestUtils.setField(project, "id", 1L);
    project.setName("サンプルPJ");

    issue = new Issue();
    ReflectionTestUtils.setField(issue, "id", 10L);
    issue.setProject(project);
    issue.setSubject("テストチケット");

    user = new User();
    ReflectionTestUtils.setField(user, "id", 100L);
    user.setDisplayName("山田 太郎");
  }

  @Test
  void uploadsValidImageSanitizesFileNameAndRecordsJournal() {
    MockMultipartFile png =
        new MockMultipartFile(
            "file", "../../dir\\画面キャプチャ.png", "image/png", new byte[] {1, 2, 3, 4});

    when(issueRepository.findById(10L)).thenReturn(Optional.of(issue));
    doNothing().when(authorizationService).requireProjectPermission(1L, 100L, "ISSUE_EDIT");
    when(issueAttachmentRepository.countByIssueId(10L)).thenReturn(0L);
    when(userRepository.findById(100L)).thenReturn(Optional.of(user));
    when(issueAttachmentRepository.save(any(IssueAttachment.class)))
        .thenAnswer(
            inv -> {
              IssueAttachment att = inv.getArgument(0);
              ReflectionTestUtils.setField(att, "id", 55L);
              return att;
            });

    IssueAttachmentResponse res = service.uploadAttachment(10L, png, "再現スクショ", 100L);

    assertThat(res.id()).isEqualTo(55L);
    assertThat(res.fileName()).isEqualTo("画面キャプチャ.png");
    assertThat(res.contentType()).isEqualTo("image/png");
    assertThat(res.imagePreviewable()).isTrue();
    assertThat(res.fileSize()).isEqualTo(4L);

    ArgumentCaptor<IssueJournal> journalCap = ArgumentCaptor.forClass(IssueJournal.class);
    verify(issueJournalRepository).save(journalCap.capture());
    assertThat(journalCap.getValue().getNotes()).contains("添付ファイルを追加しました: 画面キャプチャ.png");
  }

  @Test
  void rejectsEmptyOversizeOverCountAndForbiddenExtensions() {
    when(issueRepository.findById(10L)).thenReturn(Optional.of(issue));
    doNothing().when(authorizationService).requireProjectPermission(1L, 100L, "ISSUE_EDIT");

    // 0 バイト拒否
    MockMultipartFile empty = new MockMultipartFile("file", "a.txt", "text/plain", new byte[0]);
    assertThatThrownBy(() -> service.uploadAttachment(10L, empty, null, 100L))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("空ファイル");

    // 10MB 超過拒否
    byte[] tooBig = new byte[(int) IssueAttachmentService.MAX_FILE_SIZE_BYTES + 1];
    MockMultipartFile bigFile = new MockMultipartFile("file", "big.pdf", "application/pdf", tooBig);
    assertThatThrownBy(() -> service.uploadAttachment(10L, bigFile, null, 100L))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("10MB");

    // 20 件上限拒否
    when(issueAttachmentRepository.countByIssueId(10L)).thenReturn(20L);
    MockMultipartFile okTxt =
        new MockMultipartFile(
            "file", "ok.txt", "text/plain", "hello".getBytes(StandardCharsets.UTF_8));
    assertThatThrownBy(() -> service.uploadAttachment(10L, okTxt, null, 100L))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("20 件");

    // 禁止拡張子（svg, html, exe）拒否
    when(issueAttachmentRepository.countByIssueId(10L)).thenReturn(0L);
    for (String badName : new String[] {"xss.svg", "page.html", "malware.exe", "noext"}) {
      MockMultipartFile bad =
          new MockMultipartFile(
              "file", badName, "application/octet-stream", "x".getBytes(StandardCharsets.UTF_8));
      assertThatThrownBy(() -> service.uploadAttachment(10L, bad, null, 100L))
          .isInstanceOf(IllegalArgumentException.class);
    }
  }
}
