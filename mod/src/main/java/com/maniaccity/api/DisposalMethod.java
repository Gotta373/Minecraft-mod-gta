package com.maniaccity.api;

/** A way to get rid of (or transform) a body. Return true if the click was handled. */
public interface DisposalMethod extends Identified {
    boolean tryDispose(DisposalContext ctx);
}
