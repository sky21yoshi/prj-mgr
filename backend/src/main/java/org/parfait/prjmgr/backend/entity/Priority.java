package org.parfait.prjmgr.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** チケット優先度マスタエンティティ。 */
@Entity
@Table(name = "priorities")
public class Priority {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, unique = true, length = 64)
  private String name;

  @Column(name = "is_default", nullable = false)
  private boolean defaultPriority = false;

  @Column(name = "display_order", nullable = false)
  private int displayOrder = 0;

  public Long getId() {
    return id;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public boolean isDefaultPriority() {
    return defaultPriority;
  }

  public void setDefaultPriority(boolean defaultPriority) {
    this.defaultPriority = defaultPriority;
  }

  public int getDisplayOrder() {
    return displayOrder;
  }

  public void setDisplayOrder(int displayOrder) {
    this.displayOrder = displayOrder;
  }
}
