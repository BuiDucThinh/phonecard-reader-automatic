package com.axon.axoncardreader;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.Log;

import com.axon.axoncardreader.ui.camera.GraphicOverlay;
import com.google.android.gms.vision.text.Text;
import com.google.android.gms.vision.text.TextBlock;


import java.util.List;

import static com.axon.axoncardreader.OcrCaptureActivity.Pin;
import static com.axon.axoncardreader.OcrCaptureActivity.Seri;
import static com.axon.axoncardreader.OcrCaptureActivity.Pins;
import static com.axon.axoncardreader.OcrCaptureActivity.Seris;
import static com.axon.axoncardreader.OcrCaptureActivity.PinRepeatTimes;
import static com.axon.axoncardreader.OcrCaptureActivity.SeriRepeatTimes;
import static com.axon.axoncardreader.OcrCaptureActivity.PinOLD;
import static com.axon.axoncardreader.OcrCaptureActivity.SeriOLD;
import static com.axon.axoncardreader.OcrCaptureActivity.readSuccess;

/**
 * Graphic instance for rendering TextBlock position, size, and ID within an associated graphic
 * overlay view.
 */
public class OcrGraphic extends GraphicOverlay.Graphic {

    // variables for filter noise
    final int THRESHOLD = 4;
    int index;


    private int id;

    private static final int TEXT_COLOR = Color.RED;
    private  static final int SERI_COLOR = Color.WHITE;

    private static Paint rectPaint;
    private static Paint textPaint;
    private static Paint seriTextPaint;
    private final TextBlock textBlock;

    OcrGraphic(GraphicOverlay overlay, TextBlock text) {
        super(overlay);

        textBlock = text;

        if (rectPaint == null) {
            rectPaint = new Paint();
            rectPaint.setColor(TEXT_COLOR);
            rectPaint.setStyle(Paint.Style.STROKE);
            rectPaint.setStrokeWidth(4.0f);
        }

        if (textPaint == null) {
            textPaint = new Paint();
            textPaint.setColor(TEXT_COLOR);
            textPaint.setTextSize(40.0f);
        }

        if (seriTextPaint == null){
            seriTextPaint = new Paint();
            seriTextPaint.setColor(SERI_COLOR);
            seriTextPaint.setTextSize(40.0f);
        }
        // Redraw the overlay, as this graphic has been added.
        postInvalidate();
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public TextBlock getTextBlock() {
        return textBlock;
    }

    /**
     * Checks whether a point is within the bounding box of this graphic.
     * The provided point should be relative to this graphic's containing overlay.
     * @param x An x parameter in the relative context of the canvas.
     * @param y A y parameter in the relative context of the canvas.
     * @return True if the provided point is contained within this graphic's bounding box.
     */
    public boolean contains(float x, float y) {
        if (textBlock == null) {
            return false;
        }
        RectF rect = new RectF(textBlock.getBoundingBox());
        rect = translateRect(rect);
        return rect.contains(x, y);
    }

    /**
     * Draws the text block annotations for position, size, and raw value on the supplied canvas.
     */
    @Override
    public void draw(Canvas canvas) {
        if (textBlock == null) {
            return;
        }

        // Draws the bounding box around the TextBlock.
        RectF rect = new RectF(textBlock.getBoundingBox());
        rect = translateRect(rect);
        //canvas.drawRect(rect, rectPaint);

        // Break the text into multiple lines and draw each one according to its own bounding box.
        List<? extends Text> textComponents = textBlock.getComponents();
        for(Text currentText : textComponents) {
            float left = translateX(currentText.getBoundingBox().left);
            float bottom = translateY(currentText.getBoundingBox().bottom);
            //canvas.drawText(currentText.getValue(), left, bottom-45, textPaint);

            // filter noise
            String data = currentText.getValue().replaceAll("[^\\d]", "");
            if(data.length() >= 8){
                canvas.drawText(currentText.getValue(), left, bottom-45, textPaint);
            }
            if(data.length() == 13){
                index = Pins.indexOf(data);
                Log.e("index ", String.valueOf(index));
                if(index >= 0){
                    Log.e("data index ", data + " " + String.valueOf(index));
                    PinRepeatTimes.set(index,PinRepeatTimes.get(index) +1);
                    Log.e("data Repeat Times ", String.valueOf(PinRepeatTimes.get(index)));
                    if(PinRepeatTimes.get(index) >= THRESHOLD){
                        Pin = data;
                    }
                }
                else{
                    Pins.add(data);
                    PinRepeatTimes.add(1);
                }
                for(String a:Pins){
                    Log.e("Pins---: ", a);
                }
                for(int b:PinRepeatTimes){
                    Log.e("PinRepeatTimes---: ", String.valueOf(b));
                }
            }
            else if(data.length() == 11){

                index = Seris.indexOf(data);
                Log.e("index ", String.valueOf(index));
                if(index >= 0){
                    Log.e("seri index ", data + " " + String.valueOf(index));
                    SeriRepeatTimes.set(index,SeriRepeatTimes.get(index) +1);
                    Log.e("seri Repeat Times ", String.valueOf(SeriRepeatTimes.get(index)));
                    if(SeriRepeatTimes.get(index) >= THRESHOLD){
                        Seri = data;
                    }
                }
                else{
                    Seris.add(data);
                    SeriRepeatTimes.add(1);
                }
            }

            if(Pin != "" && Seri != ""){

                Log.e("Pin - PinOLD ", Pin + " - " + PinOLD);
                Log.e("Seri - SeriOLD ", Seri + " - " + SeriOLD);
                if(!Pin.equals(PinOLD) && !Seri.equals(SeriOLD)){
                    // set flag to true
                    readSuccess = true;
                    PinOLD = Pin;
                    SeriOLD = Seri;
                }
            }

            /*
            if(PinOLD != "" && SeriOLD != ""){
                canvas.drawText(PinOLD, 60, 45, seriTextPaint);
                canvas.drawText(SeriOLD, 60, 90, seriTextPaint);
            }
            */

        }
    }
}
