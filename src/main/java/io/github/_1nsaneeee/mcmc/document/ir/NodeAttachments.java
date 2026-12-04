package io.github._1nsaneeee.mcmc.document.ir;

/**
 * Orthogonal interaction attachments resolved from tag attributes via TagPropertyHandlers.
 */
public record NodeAttachments(HoverAttachment hover, ClickAttachment click) {
    public static final NodeAttachments NONE = new NodeAttachments(null, null);

    public NodeAttachments withHover(HoverAttachment nextHover) {
        return new NodeAttachments(nextHover != null ? nextHover : this.hover, this.click);
    }

    public NodeAttachments withClick(ClickAttachment nextClick) {
        return new NodeAttachments(this.hover, nextClick != null ? nextClick : this.click);
    }
}
