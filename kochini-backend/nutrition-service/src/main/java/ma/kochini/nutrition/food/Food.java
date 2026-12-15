package ma.kochini.nutrition.food;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * A food with its nutrition values for one reference portion ({@code per} grams or millilitres).
 * GENERIC: built-in basics, OFF: imported from Open Food Facts (per 100 g/ml, with product photos),
 * CUSTOM: created by one user and only visible to them.
 */
@Entity
@Table(name = "foods")
public class Food {
    public enum Source { GENERIC, OFF, CUSTOM }

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Source source;

    /** EAN/UPC for Open Food Facts products. */
    private String barcode;

    @Column(nullable = false)
    private String name;

    private String brand;

    @Column(nullable = false)
    private double per;

    @Column(nullable = false)
    private String unit;

    @Column(nullable = false)
    private double kcal;

    @Column(nullable = false)
    private double protein;

    @Column(nullable = false)
    private double carbs;

    @Column(nullable = false)
    private double fat;

    private Double fiber;
    private Double sugars;
    private Double salt;

    @Column(name = "nutri_score")
    private String nutriScore;

    @Column(name = "image_url")
    private String imageUrl;

    @Column(name = "thumb_url")
    private String thumbUrl;

    @Column(name = "owner_id")
    private UUID ownerId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Food() {}

    public Food(UUID id, Source source, Instant createdAt) {
        this.id = id;
        this.source = source;
        this.createdAt = createdAt;
    }

    public boolean visibleTo(UUID user) {
        return ownerId == null || ownerId.equals(user);
    }

    public UUID getId() { return id; }
    public Source getSource() { return source; }
    public String getBarcode() { return barcode; }
    public void setBarcode(String barcode) { this.barcode = barcode; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getBrand() { return brand; }
    public void setBrand(String brand) { this.brand = brand; }
    public double getPer() { return per; }
    public void setPer(double per) { this.per = per; }
    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }
    public double getKcal() { return kcal; }
    public void setKcal(double kcal) { this.kcal = kcal; }
    public double getProtein() { return protein; }
    public void setProtein(double protein) { this.protein = protein; }
    public double getCarbs() { return carbs; }
    public void setCarbs(double carbs) { this.carbs = carbs; }
    public double getFat() { return fat; }
    public void setFat(double fat) { this.fat = fat; }
    public Double getFiber() { return fiber; }
    public void setFiber(Double fiber) { this.fiber = fiber; }
    public Double getSugars() { return sugars; }
    public void setSugars(Double sugars) { this.sugars = sugars; }
    public Double getSalt() { return salt; }
    public void setSalt(Double salt) { this.salt = salt; }
    public String getNutriScore() { return nutriScore; }
    public void setNutriScore(String nutriScore) { this.nutriScore = nutriScore; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public String getThumbUrl() { return thumbUrl; }
    public void setThumbUrl(String thumbUrl) { this.thumbUrl = thumbUrl; }
    public UUID getOwnerId() { return ownerId; }
    public void setOwnerId(UUID ownerId) { this.ownerId = ownerId; }
}
