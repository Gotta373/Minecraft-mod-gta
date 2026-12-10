package com.maniaccity.dispatch;

/** Kinds of emergency calls. Each is answered by the matching profession (see Profession.responds). */
public enum DispatchType {
    POLICE("police"),
    FIRE("fire"),
    MEDIC("ambulance");

    private final String command;

    DispatchType(String command) {
        this.command = command;
    }

    /** Word used in /phone call <word>. */
    public String command() {
        return command;
    }

    public static DispatchType byCommand(String word) {
        for (DispatchType t : values()) if (t.command.equals(word)) return t;
        return null;
    }
}
