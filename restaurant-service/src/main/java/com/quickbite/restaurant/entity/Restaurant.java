package com.quickbite.restaurant.entity;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * A restaurant listed on DemandBite.
 */
@Entity
@Table(name = "restaurants")
public class Restaurant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    /** Short marketing line shown under the restaurant name. */
    @Column(name = "tagline", length = 160)
    private String tagline;

    @Column(name = "description", length = 600)
    private String description;

    @Column(name = "cuisine", nullable = false, length = 80)
    private String cuisine;

    @Column(name = "address_line", length = 200)
    private String addressLine;

    @Column(name = "city", length = 80)
    private String city;

    @Column(name = "phone", length = 20)
    private String phone;

    /** Average customer rating (0 - 5). */
    @Column(name = "rating", precision = 2, scale = 1)
    private BigDecimal rating;

    @Column(name = "delivery_time_minutes")
    private Integer deliveryTimeMinutes;

    /** Approximate cost for two people, in INR. */
    @Column(name = "price_for_two", precision = 10, scale = 2)
    private BigDecimal priceForTwo;

    /** Optional image URL. When empty the frontend draws a themed placeholder. */
    @Column(name = "image_url", length = 300)
    private String imageUrl;

    /** Theme key used by the frontend placeholder (biryani, pizza, south-indian, burger ...). */
    @Column(name = "image_keyword", length = 40)
    private String imageKeyword;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    /** Auth Service user id; intentionally not a cross-service JPA relationship. */
    @Column(name = "owner_user_id")
    private Long ownerUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Restaurant() {
        // required by JPA
    }

    public Restaurant(String name, String cuisine) {
        this.name = name;
        this.cuisine = cuisine;
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getTagline() {
        return tagline;
    }

    public void setTagline(String tagline) {
        this.tagline = tagline;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getCuisine() {
        return cuisine;
    }

    public void setCuisine(String cuisine) {
        this.cuisine = cuisine;
    }

    public String getAddressLine() {
        return addressLine;
    }

    public void setAddressLine(String addressLine) {
        this.addressLine = addressLine;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public BigDecimal getRating() {
        return rating;
    }

    public void setRating(BigDecimal rating) {
        this.rating = rating;
    }

    public Integer getDeliveryTimeMinutes() {
        return deliveryTimeMinutes;
    }

    public void setDeliveryTimeMinutes(Integer deliveryTimeMinutes) {
        this.deliveryTimeMinutes = deliveryTimeMinutes;
    }

    public BigDecimal getPriceForTwo() {
        return priceForTwo;
    }

    public void setPriceForTwo(BigDecimal priceForTwo) {
        this.priceForTwo = priceForTwo;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public String getImageKeyword() {
        return imageKeyword;
    }

    public void setImageKeyword(String imageKeyword) {
        this.imageKeyword = imageKeyword;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public Long getOwnerUserId() {
        return ownerUserId;
    }

    public void setOwnerUserId(Long ownerUserId) {
        this.ownerUserId = ownerUserId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
