package it.massi.taskboard.user;

import it.massi.taskboard.error.NotFoundException;

/** It can happen with a valid access token, if its user was deleted in the meantime. */
public class UserNotFoundException extends NotFoundException {

    public UserNotFoundException(Long userId) {
        super("User " + userId + " not found");
    }
}
