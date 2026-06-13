package com.axon.axoncardreader;

import android.util.Log;
import android.util.SparseArray;

import com.axon.axoncardreader.ui.camera.GraphicOverlay;
import com.google.android.gms.vision.Detector;
import com.google.android.gms.vision.text.TextBlock;

import java.util.ArrayList;
import java.util.List;

/**
 * A very simple Processor which gets detected TextBlocks and adds them to the overlay
 * as OcrGraphics.
 */
public class OcrDetectorProcessor implements Detector.Processor<TextBlock> {

    // thinhdb - filter noise
    List<String> Pins =  new ArrayList<String>();
    List<String> Seris = new ArrayList<String>();
    List<Integer> PinRepeatTimes = new ArrayList<Integer>();
    List<Integer> SeriRepeatTimes = new ArrayList<Integer>();
    public static String Pin = "";
    public static String Seri = "";
    public static String Pin2 = "";
    public static String Seri2 = "";
    final int THRESHOLD = 2;
    int index;
    public static boolean alreadyWrite = false;

// thinhdb


    private GraphicOverlay<OcrGraphic> graphicOverlay;

    OcrDetectorProcessor(GraphicOverlay<OcrGraphic> ocrGraphicOverlay) {
        graphicOverlay = ocrGraphicOverlay;
    }

    /**
     * Called by the detector to deliver detection results.
     * If your application called for it, this could be a place to check for
     * equivalent detections by tracking TextBlocks that are similar in location and content from
     * previous frames, or reduce noise by eliminating TextBlocks that have not persisted through
     * multiple detections.
     */
    @Override
    public void receiveDetections(Detector.Detections<TextBlock> detections) {
        graphicOverlay.clear();
        SparseArray<TextBlock> items = detections.getDetectedItems();
        for (int i = 0; i < items.size(); ++i) {
            TextBlock item = items.valueAt(i);
            if (item != null && item.getValue() != null) {
                Log.d("OcrDetectorProcessor",String.valueOf(i) + " " + "Text detected! " + item.getValue());
                OcrGraphic graphic = new OcrGraphic(graphicOverlay, item);
                graphicOverlay.add(graphic);
            }
            /*
            //String data = item.getValue().replace(" ","");
            String data = item.getValue().replaceAll("[^\\d]", "");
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

                    ///////////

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

                Log.e("Pin - Pin2 ", Pin + " - " + Pin2);
                Log.e("Seri - Seri2 ", Seri + " - " + Seri2);
                if(!Pin.equals(Pin2) && !Seri.equals(Seri2)){
                    try {
                        Log.e("Pin - Pin2 ", Pin + " - " + Pin2);
                        Log.e("Seri - Seri2 ", Seri + " - " + Seri2);
                        Log.e("thinhdb3", "try to write");
                        FileWriter fw = new FileWriter(myExternalFile, true);
                        fw.append(Pin + "\t" + Seri + "\n");
                        //fw.append()
                        //fw.flush();
                        fw.close();
                        Log.e("thinhdb3", "write success");
                    } catch (IOException e) {
                        e.printStackTrace();
                    }
                    Pin2 = Pin;
                    Seri2 = Seri;
                }


                Pin = "";
                Seri = "";
                Pins.clear();
                Seris.clear();
                PinRepeatTimes.clear();
                SeriRepeatTimes.clear();
            }
            */

        }
    }

    /**
     * Frees the resources associated with this detection processor.
     */
    @Override
    public void release() {
        graphicOverlay.clear();
    }
}

