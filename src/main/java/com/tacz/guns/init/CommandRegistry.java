package com.tacz.guns.init;

import com.tacz.guns.command.RootCommand;
public final class CommandRegistry {
    public static void onServerStaring(RegisterCommandsEvent event) {
        RootCommand.register(event.getDispatcher());
    }
}
