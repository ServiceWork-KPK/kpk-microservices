package ru.kpk.courses_service.model;

import jakarta.persistence.*;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "lessons")
public class Lesson {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "module_id", nullable = false)
    private Module module;

    @Column(nullable = false, length = 500)
    private String title;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "lesson_materials", joinColumns = @JoinColumn(name = "lesson_id"))
    @Column(name = "material_url")
    private List<String> materials;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder;

    public Lesson() {}

    public UUID getId() { return id; }
    public Module getModule() { return module; }
    public void setModule(Module module) { this.module = module; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public List<String> getMaterials() { return materials; }
    public void setMaterials(List<String> materials) { this.materials = materials; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
}
