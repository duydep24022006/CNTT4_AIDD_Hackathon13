package com.deskhub.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;

@Entity
@Table(name = "extension_logs")
public class ExtensionLog {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "booking_id", nullable = false)
  private Long bookingId;

  @Column(name = "old_end_date", nullable = false)
  private LocalDate oldEndDate;

  @Column(name = "new_end_date", nullable = false)
  private LocalDate newEndDate;

  @Column(name = "extra_days", nullable = false)
  private int extraDays;

  @Column(nullable = false)
  private int fee;

  @Column(name = "extended_at", nullable = false)
  private LocalDate extendedAt;

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }

  public Long getBookingId() { return bookingId; }
  public void setBookingId(Long bookingId) { this.bookingId = bookingId; }

  public LocalDate getOldEndDate() { return oldEndDate; }
  public void setOldEndDate(LocalDate oldEndDate) { this.oldEndDate = oldEndDate; }

  public LocalDate getNewEndDate() { return newEndDate; }
  public void setNewEndDate(LocalDate newEndDate) { this.newEndDate = newEndDate; }

  public int getExtraDays() { return extraDays; }
  public void setExtraDays(int extraDays) { this.extraDays = extraDays; }

  public int getFee() { return fee; }
  public void setFee(int fee) { this.fee = fee; }

  public LocalDate getExtendedAt() { return extendedAt; }
  public void setExtendedAt(LocalDate extendedAt) { this.extendedAt = extendedAt; }
}
