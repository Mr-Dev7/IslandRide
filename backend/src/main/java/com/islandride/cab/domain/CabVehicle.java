package com.islandride.cab.domain;

import com.islandride.core.domain.BaseEntity;
import com.islandride.geography.domain.Island;
import com.islandride.partner.domain.Business;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "cab_vehicles")
public class CabVehicle extends BaseEntity {

    @Column(name = "public_id", nullable = false, unique = true, length = 36, updatable = false)
    private String publicId = "cab_" + UUID.randomUUID().toString().replace("-", "");

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "business_id", nullable = false)
    private Business business;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "primary_island_id", nullable = false)
    private Island primaryIsland;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private CabCategory category;

    @Column(name = "title", nullable = false, length = 150)
    private String title;

    @Column(name = "make", nullable = false, length = 100)
    private String make;

    @Column(name = "model", nullable = false, length = 100)
    private String model;

    @Column(name = "model_year", nullable = false)
    private int modelYear;

    @Column(name = "registration_number", nullable = false, unique = true, length = 30)
    private String registrationNumber;

    @Column(name = "color", length = 50)
    private String color;

    @Column(name = "fuel_type", nullable = false, length = 30)
    private String fuelType = "DIESEL";

    @Column(name = "ac_type", nullable = false, length = 30)
    private String acType = "AC";

    @Column(name = "seating_capacity", nullable = false)
    private int seatingCapacity = 4;

    @Column(name = "luggage_capacity", nullable = false)
    private int luggageCapacity = 2;

    @Column(name = "base_daily_rate", nullable = false, precision = 10, scale = 2)
    private BigDecimal baseDailyRate = BigDecimal.valueOf(3500.00);

    @Column(name = "base_hourly_rate", nullable = false, precision = 10, scale = 2)
    private BigDecimal baseHourlyRate = BigDecimal.valueOf(600.00);

    @Column(name = "included_km_per_day", nullable = false)
    private int includedKmPerDay = 100;

    @Column(name = "included_km_per_hour", nullable = false)
    private int includedKmPerHour = 15;

    @Column(name = "extra_km_rate", nullable = false, precision = 10, scale = 2)
    private BigDecimal extraKmRate = BigDecimal.valueOf(20.00);

    @Column(name = "extra_hour_rate", nullable = false, precision = 10, scale = 2)
    private BigDecimal extraHourRate = BigDecimal.valueOf(200.00);

    @Column(name = "driver_allowance_per_day", nullable = false, precision = 10, scale = 2)
    private BigDecimal driverAllowancePerDay = BigDecimal.valueOf(500.00);

    @Column(name = "verification_status", nullable = false, length = 30)
    private String verificationStatus = "APPROVED";

    @Column(name = "status", nullable = false, length = 30)
    private String status = "AVAILABLE";

    @Column(name = "primary_image_url", length = 255)
    private String primaryImageUrl;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @PrePersist
    protected void onCreate() {
        if (publicId == null) {
            publicId = "cab_" + UUID.randomUUID().toString().replace("-", "");
        }
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        if (updatedAt == null) {
            updatedAt = Instant.now();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public String getPublicId() {
        return publicId;
    }

    public void setPublicId(String publicId) {
        this.publicId = publicId;
    }

    public Business getBusiness() {
        return business;
    }

    public void setBusiness(Business business) {
        this.business = business;
    }

    public Island getPrimaryIsland() {
        return primaryIsland;
    }

    public void setPrimaryIsland(Island primaryIsland) {
        this.primaryIsland = primaryIsland;
    }

    public CabCategory getCategory() {
        return category;
    }

    public void setCategory(CabCategory category) {
        this.category = category;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getMake() {
        return make;
    }

    public void setMake(String make) {
        this.make = make;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public int getModelYear() {
        return modelYear;
    }

    public void setModelYear(int modelYear) {
        this.modelYear = modelYear;
    }

    public String getRegistrationNumber() {
        return registrationNumber;
    }

    public void setRegistrationNumber(String registrationNumber) {
        this.registrationNumber = registrationNumber;
    }

    public String getColor() {
        return color;
    }

    public void setColor(String color) {
        this.color = color;
    }

    public String getFuelType() {
        return fuelType;
    }

    public void setFuelType(String fuelType) {
        this.fuelType = fuelType;
    }

    public String getAcType() {
        return acType;
    }

    public void setAcType(String acType) {
        this.acType = acType;
    }

    public int getSeatingCapacity() {
        return seatingCapacity;
    }

    public void setSeatingCapacity(int seatingCapacity) {
        this.seatingCapacity = seatingCapacity;
    }

    public int getLuggageCapacity() {
        return luggageCapacity;
    }

    public void setLuggageCapacity(int luggageCapacity) {
        this.luggageCapacity = luggageCapacity;
    }

    public BigDecimal getBaseDailyRate() {
        return baseDailyRate;
    }

    public void setBaseDailyRate(BigDecimal baseDailyRate) {
        this.baseDailyRate = baseDailyRate;
    }

    public BigDecimal getBaseHourlyRate() {
        return baseHourlyRate;
    }

    public void setBaseHourlyRate(BigDecimal baseHourlyRate) {
        this.baseHourlyRate = baseHourlyRate;
    }

    public int getIncludedKmPerDay() {
        return includedKmPerDay;
    }

    public void setIncludedKmPerDay(int includedKmPerDay) {
        this.includedKmPerDay = includedKmPerDay;
    }

    public int getIncludedKmPerHour() {
        return includedKmPerHour;
    }

    public void setIncludedKmPerHour(int includedKmPerHour) {
        this.includedKmPerHour = includedKmPerHour;
    }

    public BigDecimal getExtraKmRate() {
        return extraKmRate;
    }

    public void setExtraKmRate(BigDecimal extraKmRate) {
        this.extraKmRate = extraKmRate;
    }

    public BigDecimal getExtraHourRate() {
        return extraHourRate;
    }

    public void setExtraHourRate(BigDecimal extraHourRate) {
        this.extraHourRate = extraHourRate;
    }

    public BigDecimal getDriverAllowancePerDay() {
        return driverAllowancePerDay;
    }

    public void setDriverAllowancePerDay(BigDecimal driverAllowancePerDay) {
        this.driverAllowancePerDay = driverAllowancePerDay;
    }

    public String getVerificationStatus() {
        return verificationStatus;
    }

    public void setVerificationStatus(String verificationStatus) {
        this.verificationStatus = verificationStatus;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getPrimaryImageUrl() {
        return primaryImageUrl;
    }

    public void setPrimaryImageUrl(String primaryImageUrl) {
        this.primaryImageUrl = primaryImageUrl;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}

