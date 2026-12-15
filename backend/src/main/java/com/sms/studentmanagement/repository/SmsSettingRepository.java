package com.sms.studentmanagement.repository;

import com.sms.studentmanagement.entity.SmsSetting;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SmsSettingRepository extends JpaRepository<SmsSetting, Long> {
}
