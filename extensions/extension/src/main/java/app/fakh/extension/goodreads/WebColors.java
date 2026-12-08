/*
 * Copyright 2026 amfakh
 * SPDX-License-Identifier: GPL-3.0-only
 */

package app.fakh.extension.goodreads;

import android.content.Context;
import android.os.Build;
import android.webkit.WebView;

import app.fakh.extension.shared.MaterialYou;

/** The wallpaper colors for the goodreads.com pages the app opens in a WebView (such as Settings). */
@SuppressWarnings("unused")
public final class WebColors {
    private WebColors() {
    }

    /**
     * Repaints the loaded page, and whatever it adds later. Greens and teals become the accent, and grays, beiges and
     * browns become the surface, text and border role of the same lightness. Other colors keep their value. In the
     * dark theme light values are mapped too, because most pages are light and the WebView darkens them itself.
     */
    private static final String SCRIPT = "(function(c){"
            + "if(!/(^|\\.)goodreads\\.com$/.test(location.hostname)||window.fakhColors)return;window.fakhColors=true;"
            + "function hsl(v){var m=v.match(/[\\d.]+/g);if(!m||(m.length>3&&+m[3]<0.9))return null;"
            + "var r=m[0]/255,g=m[1]/255,b=m[2]/255,hi=Math.max(r,g,b),lo=Math.min(r,g,b),d=hi-lo,l=(hi+lo)/2;"
            + "var s=d?d/(1-Math.abs(2*l-1)):0;"
            + "var h=!d?0:hi==r?60*(((g-b)/d+6)%6):hi==g?60*((b-r)/d+2):60*((r-g)/d+4);"
            + "return {h:h,s:s,l:l,d:d};}"
            + "function teal(x){return x&&x.h>=140&&x.h<=195&&x.s>0.2&&x.l>0.15&&x.l<0.8;}"
            + "function onTeal(e){for(;e&&e.nodeType==1;e=e.parentElement){"
            + "var x=hsl(getComputedStyle(e).backgroundColor);if(x)return teal(x);}return false;}"
            + "function role(v,kind){var x=hsl(v);if(!x)return null;if(teal(x))return c.accent;var l=x.l;"
            + "var warm=x.h>=15&&x.h<=75&&(l>0.82||l<0.3);"
            + "if(x.s>0.15&&x.d>0.06&&!warm)return null;"
            + "if(kind=='border')return c.border;"
            + "if(c.night){"
            + "if(kind=='background')return l<0.1||l>0.98?c.surface:l<0.2||l>0.93?c.card:l<0.35||l>0.75?c.high:null;"
            + "return l>0.75||l<0.3?c.text:c.subtext;}"
            + "if(kind=='background')return l>0.98?c.surface:l>0.93?c.card:l>0.85?c.high:null;"
            + "return l<0.3?c.text:l<0.65?c.subtext:null;}"
            + "function paint(e){"
            + "if(!e.style||e.tagName=='IMG')return;var s=getComputedStyle(e);"
            + "var all=[['color',s.color,'text'],['background-color',s.backgroundColor,'background']];"
            + "['top','right','bottom','left'].forEach(function(side){"
            + "if(parseFloat(s.getPropertyValue('border-'+side+'-width')))"
            + "all.push(['border-'+side+'-color',s.getPropertyValue('border-'+side+'-color'),'border']);});"
            + "var on=c.night&&onTeal(e)&&hsl(s.color)&&hsl(s.color).l>0.9;"
            + "all.map(function(p){return [p[0],on&&p[2]=='text'?c.onAccent:role(p[1],p[2])];}).forEach(function(p){"
            + "if(p[1])e.style.setProperty(p[0],p[1],'important');});}"
            // Children are painted before their parents, so none reads a text color a parent has already changed.
            + "function tree(n){var all=[n].concat(Array.prototype.slice.call(n.querySelectorAll('*')));"
            + "for(var i=all.length-1;i>=0;i--)paint(all[i]);}"
            + "document.documentElement.style.setProperty('background-color',c.surface,'important');"
            + "tree(document.body);"
            // The touch highlight and the text selection are blue by default.
            + "var h=document.createElement('style');h.textContent='*{-webkit-tap-highlight-color:'+c.accent+'40!important}"
            + "::selection{background:'+c.accent+'66}';document.head.appendChild(h);"
            + "new MutationObserver(function(list){list.forEach(function(m){m.addedNodes.forEach(function(n){"
            + "if(n.nodeType==1)tree(n);});});}).observe(document.body,{childList:true,subtree:true});"
            + "})";

    /** Called when one of the app's web pages finishes loading. */
    public static void apply(WebView webView) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return;
        }
        Context context = webView.getContext();
        boolean night = MaterialYou.night(context);
        boolean roles = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE;
        int surface;
        int card;
        int high;
        int border;
        int text;
        int subtext;
        if (night) {
            surface = roles ? android.R.color.system_surface_dark : android.R.color.system_neutral1_900;
            card = roles ? android.R.color.system_surface_container_dark : android.R.color.system_neutral1_900;
            high = roles ? android.R.color.system_surface_container_high_dark : android.R.color.system_neutral2_800;
            border = roles ? android.R.color.system_surface_container_highest_dark : android.R.color.system_neutral2_700;
            text = roles ? android.R.color.system_on_surface_dark : android.R.color.system_neutral1_100;
            subtext = roles ? android.R.color.system_on_surface_variant_dark : android.R.color.system_neutral2_200;
        } else {
            surface = roles ? android.R.color.system_surface_light : android.R.color.system_neutral2_50;
            card = roles ? android.R.color.system_surface_container_low_light : android.R.color.system_neutral2_100;
            high = roles ? android.R.color.system_surface_container_high_light : android.R.color.system_neutral2_100;
            border = roles ? android.R.color.system_surface_container_highest_light : android.R.color.system_neutral2_200;
            text = roles ? android.R.color.system_on_surface_light : android.R.color.system_neutral1_900;
            subtext = roles ? android.R.color.system_on_surface_variant_light : android.R.color.system_neutral2_700;
        }
        int accent = night ? android.R.color.system_accent1_200 : android.R.color.system_accent1_600;
        webView.evaluateJavascript(SCRIPT + "({night:" + night
                + ",accent:" + css(context, accent)
                + ",onAccent:" + css(context, android.R.color.system_accent1_800)
                + ",surface:" + css(context, surface)
                + ",card:" + css(context, card)
                + ",high:" + css(context, high)
                + ",border:" + css(context, border)
                + ",text:" + css(context, text)
                + ",subtext:" + css(context, subtext)
                + "})", null);
    }

    /** The color resource as a quoted CSS value. */
    private static String css(Context context, int color) {
        return String.format("'#%06x'", context.getColor(color) & 0xFFFFFF);
    }
}
