package ma.kochini.training.exercise;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Catalogue entry (FIT-035). The id is a readable slug such as "back-squat". */
@Entity
@Table(name = "exercises")
public class Exercise {
    @Id
    private String id;

    @Column(nullable = false)
    private String name;

    @Column(name = "primary_muscle", nullable = false)
    private String primaryMuscle;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "secondary_muscles", nullable = false)
    private List<String> secondaryMuscles = new ArrayList<>();

    @Column(nullable = false)
    private String equipment;

    @Column(nullable = false)
    private String type;

    @Column(nullable = false)
    private String difficulty;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(nullable = false)
    private List<String> steps = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(nullable = false)
    private List<String> alternatives = new ArrayList<>();

    @Column(nullable = false)
    private String status = "draft";

    protected Exercise() {}

    public Exercise(String id) {
        this.id = id;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getPrimaryMuscle() { return primaryMuscle; }
    public void setPrimaryMuscle(String primaryMuscle) { this.primaryMuscle = primaryMuscle; }
    public List<String> getSecondaryMuscles() { return secondaryMuscles; }
    public void setSecondaryMuscles(List<String> v) { this.secondaryMuscles = new ArrayList<>(v); }
    public String getEquipment() { return equipment; }
    public void setEquipment(String equipment) { this.equipment = equipment; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getDifficulty() { return difficulty; }
    public void setDifficulty(String difficulty) { this.difficulty = difficulty; }
    public List<String> getSteps() { return steps; }
    public void setSteps(List<String> v) { this.steps = new ArrayList<>(v); }
    public List<String> getAlternatives() { return alternatives; }
    public void setAlternatives(List<String> v) { this.alternatives = new ArrayList<>(v); }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
