package com.h2o.data;

public class DataOffsetS4 {

    public String data;
    public long s4PreviousOffset;

    public DataOffsetS4(String data, long s4PreviousOffset) {
        this.data = data;
        this.s4PreviousOffset = s4PreviousOffset;
    }

    public String getData() {
        return data;
    }

    public void setData(String data) {
        this.data = data;
    }

    public long getS4PreviousOffset() {
        return s4PreviousOffset;
    }

    public void setS4PreviousOffset(long s4PreviousOffset) {
        this.s4PreviousOffset = s4PreviousOffset;
    }
}
