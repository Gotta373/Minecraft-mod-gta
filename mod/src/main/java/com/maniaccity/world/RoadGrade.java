package com.maniaccity.world;

import java.util.Arrays;
import java.util.SortedMap;

/** Fit long terraces to a surveyed alignment. Fixed heights are street ends and actual junctions. */
public final class RoadGrade {
    private RoadGrade() {}
    private static final int RUN = 10;

    public static int[] fit(double[] terrain, SortedMap<Integer,Integer> pins) {
        double[] mean = average(average(terrain, 18), 18);
        int[] y = new int[mean.length];
        int a = pins.firstKey(), ya = pins.get(a);
        y[a] = ya;
        for (var pin : pins.entrySet()) {
            int b = pin.getKey(), yb = pin.getValue(), len = b-a;
            if (len == 0) continue;
            // Keep the whole crossing level. Short village ramps may need a steeper grade to meet the street.
            int flat = Math.min(10, Math.max(0, (len - RUN*Math.abs(yb-ya))/2));
            int start=a+flat, end=b-flat, run=end-start;
            Arrays.fill(y,a,start+1,ya);
            int count=Math.max(Math.abs(yb-ya),run/RUN);
            count=Math.min(run,Math.max(1,count));
            int x=start, height=ya;
            for(int k=1;k<=count;k++) {
                int next=start+(int)((long)run*k/count), remaining=count-k;
                int want=(int)Math.round(mean[next]);
                int target=Math.max(yb-remaining,Math.min(yb+remaining,Math.max(height-1,Math.min(height+1,want))));
                for(int i=x+1;i<=next;i++) y[i]=(int)Math.round(height+(target-height)*(i-x)/(double)(next-x));
                x=next; height=target;
            }
            Arrays.fill(y,end,b+1,yb);
            a=b; ya=yb;
        }
        return y;
    }

    private static double[] average(double[] in, int r) {
        double[] sums=new double[in.length+1], out=new double[in.length];
        for(int i=0;i<in.length;i++) sums[i+1]=sums[i]+in[i];
        for(int i=0;i<in.length;i++) {
            int a=Math.max(0,i-r), b=Math.min(in.length,i+r+1);
            out[i]=(sums[b]-sums[a])/(b-a);
        }
        return out;
    }
}
