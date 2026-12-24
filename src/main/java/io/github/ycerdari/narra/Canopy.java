package io.github.ycerdari.narra;

/** Recover antialiased coverage from the original two-tone identity sheet. */
public final class Canopy {
    private Canopy(){}
    public static int ink(int pixel,boolean dark,boolean tree){
        int red=(pixel>>>16)&255;
        double coverage=dark?(red-16.0)/(tree?145:224):(242.0-red)/238;
        int alpha=(int)Math.round(255*Math.clamp((coverage-.045)/.925,0,1));
        int rgb=dark?(tree?0xA6EFBA:0xFDF8EA):(tree?0x005432:0x061F15);
        return (alpha<<24)|rgb;
    }
}
