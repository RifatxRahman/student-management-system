package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.entity.User;
import com.sms.studentmanagement.repository.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ActorNameResolverTest {

    @Mock
    UserRepository userRepository;

    @Test
    void numericUserIdIsReplacedWithFullName() {
        User user = new User();
        user.setId(77L);
        user.setUsername("verify_staff");
        user.setFullName("Verify Staff");
        when(userRepository.findById(77L)).thenReturn(Optional.of(user));

        assertEquals("Verify Staff", new ActorNameResolver(userRepository).resolve("77"));
    }

    @Test
    void fallsBackToUsernameWhenFullNameIsBlank() {
        User user = new User();
        user.setId(78L);
        user.setUsername("verify_accountant");
        user.setFullName("  ");
        when(userRepository.findById(78L)).thenReturn(Optional.of(user));

        assertEquals("verify_accountant", new ActorNameResolver(userRepository).resolve("78"));
    }

    @Test
    void usernameStaysUnchangedButUnknownNumericIdNeverShowsNumber() {
        ActorNameResolver resolver = new ActorNameResolver(userRepository);
        assertEquals("admin", resolver.resolve("admin"));
        assertEquals("accountant1", resolver.resolve("accountant1"));
        assertEquals(ActorNameResolver.UNKNOWN_ACTOR, resolver.resolve("999"));
        assertEquals(ActorNameResolver.UNKNOWN_ACTOR, resolver.resolve(" 999 "));
        assertNull(resolver.resolve((String) null));
    }

    @Test
    void numericUserIdOverloadResolvesNameOrNull() {
        User user = new User();
        user.setId(81L);
        user.setUsername("verify_staff");
        user.setFullName("Verify Staff");
        when(userRepository.findById(81L)).thenReturn(Optional.of(user));
        when(userRepository.findById(404L)).thenReturn(Optional.empty());

        ActorNameResolver resolver = new ActorNameResolver(userRepository);
        assertEquals("Verify Staff", resolver.resolve(81L));
        assertNull(resolver.resolve(404L));
        assertNull(resolver.resolve((Long) null));
    }
}
