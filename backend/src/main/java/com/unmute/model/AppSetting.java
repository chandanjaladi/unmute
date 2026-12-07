package com.unmute.model;

import jakarta.persistence.*;
import lombok.*;

/**
 * A value the app generates once and keeps, such as its push keys. Lombok writes the getters,
 * setters and constructor.
 */
@Entity
@Table(name = "app_settings")
@Getter
@Setter
@AllArgsConstructor
public class AppSetting {

    /** Creates an empty setting, for JPA when it loads one from the database. */
    public AppSetting() {
    }

    /** The setting's name. */
    @Id
    @Column(name = "setting_name", length = 60)
    private String name;

    /** The setting's value. ("value" itself is a reserved word in SQL, hence the column name.) */
    @Column(name = "setting_value", nullable = false, length = 1000)
    private String value;
}
