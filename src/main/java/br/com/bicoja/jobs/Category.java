package br.com.bicoja.jobs;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A kind of service. The list is fixed and comes from the database migration. */
@Entity
@Table(name = "categories")
public class Category {

    @Id
    private String slug;

    private String name;

    protected Category() {
    }

    public String getSlug() { return slug; }
    public String getName() { return name; }
}
