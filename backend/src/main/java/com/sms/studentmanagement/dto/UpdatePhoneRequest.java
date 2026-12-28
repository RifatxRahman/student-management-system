package com.sms.studentmanagement.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** মোবাইল নম্বর বসানো বা বদলানোর অনুরোধ; খালি দিলে নম্বর মুছে যায়। */
public record UpdatePhoneRequest(
        @Size(max = 20)
        @Pattern(regexp = "^$|^[0-9+\\- ]{6,20}$", message = "মোবাইল নম্বর সঠিক নয়")
        String phone) {
}
