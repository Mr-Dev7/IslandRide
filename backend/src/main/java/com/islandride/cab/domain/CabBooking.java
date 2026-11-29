package com.islandride.cab.domain;

import com.islandride.core.domain.BaseEntity;
import com.islandride.geography.domain.Island;
import com.islandride.identityaccess.domain.User;
import com.islandride.partner.domain.Business;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "cab_bookings")
public class CabBooking extends BaseEntity {

    @Column(name = "public_id", nullable = false, unique = true, length = 36, updatable = false)
    private String publicId = "cbk_" + UUID.randomUUID().toString().replace("-", "");

    @Column(name = "booking_reference", nullable = false, unique = true, length = 50)
    private String bookingReference;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_user_id", nullable = false)
    private User customerUser;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "business_id", nullable = false)
    private Business business;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vehicle_id")
    private CabVehicle vehicle;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "driver_id")
    private CabDriver driver;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private CabCategory category;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "island_id", nullable = false)
    private Island island;

    @Column(name = "trip_purpose", nullable = false, length = 50)
    private String tripPurpose = "AIRPORT_TRANSFER";

    @Column(name = "duration_type", nullable = false, length = 30)
    private String durationType = "POINT_TO_POINT";

    @Column(name = "pickup_time", nullable = false)
    private Instant pickupTime;

    @Column(name = "return_time", nullable = false)
    private Instant returnTime;

    @Column(name = "duration_hours", nullable = false)
    private int durationHours = 4;

    @Column(name = "duration_days", nullable = false)
    private int durationDays = 1;

    @Column(name = "pickup_location_name", nullable = false, length = 150)
    private String pickupLocationName;

    @Column(name = "pickup_address", columnDefinition = "TEXT")
    private String pickupAddress;

    @Column(name = "destination_name", nullable = false, length = 150)
    private String destinationName;

    @Column(name = "drop_address", columnDefinition = "TEXT")
    private String dropAddress;

    @Column(name = "itinerary_notes", columnDefinition = "TEXT")
    private String itineraryNotes;

    @Column(name = "passenger_count", nullable = false)
    private int passengerCount = 1;

    @Column(name = "luggage_count", nullable = false)
    private int luggageCount = 1;

    @Column(name = "customer_name", nullable = false, length = 100)
    private String customerName;

    @Column(name = "customer_phone", nullable = false, length = 20)
    private String customerPhone;

    @Column(name = "customer_email", nullable = false, length = 100)
    private String customerEmail;

    @Column(name = "base_hire_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal baseHireAmount = BigDecimal.ZERO;

    @Column(name = "duration_rate", nullable = false, precision = 10, scale = 2)
    private BigDecimal durationRate = BigDecimal.ZERO;

    @Column(name = "included_km", nullable = false)
    private int includedKm = 50;

    @Column(name = "extra_km_estimate_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal extraKmEstimateAmount = BigDecimal.ZERO;

    @Column(name = "driver_allowance_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal driverAllowanceAmount = BigDecimal.ZERO;

    @Column(name = "applicable_taxes", nullable = false, precision = 10, scale = 2)
    private BigDecimal applicableTaxes = BigDecimal.ZERO;

    @Column(name = "platform_commission_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal platformCommissionAmount = BigDecimal.ZERO;

    @Column(name = "total_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @Column(name = "payment_status", nullable = false, length = 30)
    private String paymentStatus = "PAID";

    @Column(name = "trip_status", nullable = false, length = 30)
    private String tripStatus = "CONFIRMED";

    @Column(name = "cancellation_reason", columnDefinition = "TEXT")
    private String cancellationReason;

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @PrePersist
    protected void onCreate() {
        if (publicId == null) {
            publicId = "cbk_" + UUID.randomUUID().toString().replace("-", "");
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

    public String getBookingReference() {
        return bookingReference;
    }

    public void setBookingReference(String bookingReference) {
        this.bookingReference = bookingReference;
    }

    public User getCustomerUser() {
        return customerUser;
    }

    public void setCustomerUser(User customerUser) {
        this.customerUser = customerUser;
    }

    public Business getBusiness() {
        return business;
    }

    public void setBusiness(Business business) {
        this.business = business;
    }

    public CabVehicle getVehicle() {
        return vehicle;
    }

    public void setVehicle(CabVehicle vehicle) {
        this.vehicle = vehicle;
    }

    public CabDriver getDriver() {
        return driver;
    }

    public void setDriver(CabDriver driver) {
        this.driver = driver;
    }

    public CabCategory getCategory() {
        return category;
    }

    public void setCategory(CabCategory category) {
        this.category = category;
    }

    public Island getIsland() {
        return island;
    }

    public void setIsland(Island island) {
        this.island = island;
    }

    public String getTripPurpose() {
        return tripPurpose;
    }

    public void setTripPurpose(String tripPurpose) {
        this.tripPurpose = tripPurpose;
    }

    public String getDurationType() {
        return durationType;
    }

    public void setDurationType(String durationType) {
        this.durationType = durationType;
    }

    public Instant getPickupTime() {
        return pickupTime;
    }

    public void setPickupTime(Instant pickupTime) {
        this.pickupTime = pickupTime;
    }

    public Instant getReturnTime() {
        return returnTime;
    }

    public void setReturnTime(Instant returnTime) {
        this.returnTime = returnTime;
    }

    public int getDurationHours() {
        return durationHours;
    }

    public void setDurationHours(int durationHours) {
        this.durationHours = durationHours;
    }

    public int getDurationDays() {
        return durationDays;
    }

    public void setDurationDays(int durationDays) {
        this.durationDays = durationDays;
    }

    public String getPickupLocationName() {
        return pickupLocationName;
    }

    public void setPickupLocationName(String pickupLocationName) {
        this.pickupLocationName = pickupLocationName;
    }

    public String getPickupAddress() {
        return pickupAddress;
    }

    public void setPickupAddress(String pickupAddress) {
        this.pickupAddress = pickupAddress;
    }

    public String getDestinationName() {
        return destinationName;
    }

    public void setDestinationName(String destinationName) {
        this.destinationName = destinationName;
    }

    public String getDropAddress() {
        return dropAddress;
    }

    public void setDropAddress(String dropAddress) {
        this.dropAddress = dropAddress;
    }

    public String getItineraryNotes() {
        return itineraryNotes;
    }

    public void setItineraryNotes(String itineraryNotes) {
        this.itineraryNotes = itineraryNotes;
    }

    public int getPassengerCount() {
        return passengerCount;
    }

    public void setPassengerCount(int passengerCount) {
        this.passengerCount = passengerCount;
    }

    public int getLuggageCount() {
        return luggageCount;
    }

    public void setLuggageCount(int luggageCount) {
        this.luggageCount = luggageCount;
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public String getCustomerPhone() {
        return customerPhone;
    }

    public void setCustomerPhone(String customerPhone) {
        this.customerPhone = customerPhone;
    }

    public String getCustomerEmail() {
        return customerEmail;
    }

    public void setCustomerEmail(String customerEmail) {
        this.customerEmail = customerEmail;
    }

    public BigDecimal getBaseHireAmount() {
        return baseHireAmount;
    }

    public void setBaseHireAmount(BigDecimal baseHireAmount) {
        this.baseHireAmount = baseHireAmount;
    }

    public BigDecimal getDurationRate() {
        return durationRate;
    }

    public void setDurationRate(BigDecimal durationRate) {
        this.durationRate = durationRate;
    }

    public int getIncludedKm() {
        return includedKm;
    }

    public void setIncludedKm(int includedKm) {
        this.includedKm = includedKm;
    }

    public BigDecimal getExtraKmEstimateAmount() {
        return extraKmEstimateAmount;
    }

    public void setExtraKmEstimateAmount(BigDecimal extraKmEstimateAmount) {
        this.extraKmEstimateAmount = extraKmEstimateAmount;
    }

    public BigDecimal getDriverAllowanceAmount() {
        return driverAllowanceAmount;
    }

    public void setDriverAllowanceAmount(BigDecimal driverAllowanceAmount) {
        this.driverAllowanceAmount = driverAllowanceAmount;
    }

    public BigDecimal getApplicableTaxes() {
        return applicableTaxes;
    }

    public void setApplicableTaxes(BigDecimal applicableTaxes) {
        this.applicableTaxes = applicableTaxes;
    }

    public BigDecimal getPlatformCommissionAmount() {
        return platformCommissionAmount;
    }

    public void setPlatformCommissionAmount(BigDecimal platformCommissionAmount) {
        this.platformCommissionAmount = platformCommissionAmount;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    public String getPaymentStatus() {
        return paymentStatus;
    }

    public void setPaymentStatus(String paymentStatus) {
        this.paymentStatus = paymentStatus;
    }

    public String getTripStatus() {
        return tripStatus;
    }

    public void setTripStatus(String tripStatus) {
        this.tripStatus = tripStatus;
    }

    public String getCancellationReason() {
        return cancellationReason;
    }

    public void setCancellationReason(String cancellationReason) {
        this.cancellationReason = cancellationReason;
    }

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}

