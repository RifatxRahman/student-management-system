package com.sms.studentmanagement.repository;

import com.sms.studentmanagement.entity.FeeReminderSetting;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FeeReminderSettingRepository extends JpaRepository<FeeReminderSetting, Long> {
}
