package com.unmute.repository;

import com.unmute.model.AppSetting;
import org.springframework.data.jpa.repository.JpaRepository;

/** Reads and saves app settings by name. Spring Data writes the implementation. */
public interface AppSettingRepository extends JpaRepository<AppSetting, String> {
}
