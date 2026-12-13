package ru.kpk.courses_service.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "course_categories")
public class Category {
    @Id
    public String name;
}
