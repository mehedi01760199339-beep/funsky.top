package com.example.webview

import android.os.Build
import android.webkit.JavascriptInterface
import com.example.util.UserAgentBuilder
import org.json.JSONObject

class FunSkyJsBridge(
  private val onThemeColor: (String) -> Unit,
  private val onPageBgColor: (String) -> Unit,
  private val onSaveDataUri: (dataUri: String, fileName: String, mimeType: String) -> Unit,
) {

  @JavascriptInterface
  fun onThemeColorChanged(color: String?) {
    onThemeColor(color.orEmpty())
  }

  @JavascriptInterface
  fun onPageBgColorChanged(color: String?) {
    onPageBgColor(color.orEmpty())
  }

  @JavascriptInterface
  fun saveBase64File(dataUri: String?, fileName: String?, mimeType: String?) {
    if (!dataUri.isNullOrBlank()) {
      onSaveDataUri(dataUri, fileName.orEmpty(), mimeType.orEmpty())
    }
  }

  companion object {
    const val BRIDGE_NAME = "FunSkyBridge"

    fun buildPageHookScript(userAgent: String): String {
      val quotedUa = JSONObject.quote(userAgent)
      val quotedModel = JSONObject.quote(UserAgentBuilder.buildDeviceNameModel())
      val quotedOsVersion = JSONObject.quote(Build.VERSION.RELEASE.orEmpty().ifBlank { "14" })

      return """
      (function() {
        try {
          var customUa = $quotedUa;
          var deviceModel = $quotedModel;
          var osVersion = $quotedOsVersion;

          if (typeof navigator !== 'undefined') {
            if (!navigator.userAgent || navigator.userAgent.indexOf('FunSky') === -1) {
              try {
                Object.defineProperty(Navigator.prototype, 'userAgent', {
                  get: function() { return customUa; },
                  configurable: true
                });
              } catch (e1) {
                try {
                  Object.defineProperty(navigator, 'userAgent', {
                    get: function() { return customUa; },
                    configurable: true
                  });
                } catch (e2) {}
              }
            }

            if (navigator.userAgentData && !window.__funskyUaDataPatched) {
              window.__funskyUaDataPatched = true;
              var origUaData = navigator.userAgentData;
              var origBrands = Array.isArray(origUaData.brands) ? origUaData.brands.slice() : [];
              if (!origBrands.some(function(b) { return b && b.brand === 'FunSky'; })) {
                origBrands.push({ brand: 'FunSky', version: '1.0' });
              }
              var patchedUaData = {
                brands: origBrands,
                mobile: true,
                platform: 'Android',
                toJSON: function() {
                  return { brands: origBrands, mobile: true, platform: 'Android' };
                },
                getHighEntropyValues: function(hints) {
                  var basePromise = origUaData.getHighEntropyValues
                    ? origUaData.getHighEntropyValues(hints)
                    : Promise.resolve({});
                  return basePromise.then(function(values) {
                    var out = Object.assign({}, values);
                    out.brands = origBrands;
                    out.mobile = true;
                    out.platform = 'Android';
                    out.platformVersion = osVersion;
                    out.model = deviceModel;
                    if (Array.isArray(out.fullVersionList)) {
                      if (!out.fullVersionList.some(function(b) { return b && b.brand === 'FunSky'; })) {
                        out.fullVersionList = out.fullVersionList.concat([{ brand: 'FunSky', version: '1.0.0.0' }]);
                      }
                    }
                    return out;
                  }).catch(function() {
                    return {
                      brands: origBrands,
                      mobile: true,
                      platform: 'Android',
                      platformVersion: osVersion,
                      model: deviceModel
                    };
                  });
                }
              };
              try {
                Object.defineProperty(Navigator.prototype, 'userAgentData', {
                  get: function() { return patchedUaData; },
                  configurable: true
                });
              } catch (e3) {
                try {
                  Object.defineProperty(navigator, 'userAgentData', {
                    get: function() { return patchedUaData; },
                    configurable: true
                  });
                } catch (e4) {}
              }
            }
          }
        } catch (errUa) {}

        function readColors() {
          try {
            var metas = document.querySelectorAll('meta[name="theme-color" i]');
            var activeColor = '';
            for (var i = 0; i < metas.length; i++) {
              var m = metas[i];
              var media = m.getAttribute('media');
              var content = (m.getAttribute('content') || '').trim();
              if (!content) continue;
              if (!media || (window.matchMedia && window.matchMedia(media).matches)) {
                activeColor = content;
              }
            }
            if (!activeColor) {
              var tile = document.querySelector('meta[name="msapplication-TileColor" i]');
              if (tile) activeColor = (tile.getAttribute('content') || '').trim();
            }
            if (window.FunSkyBridge && window.FunSkyBridge.onThemeColorChanged) {
              window.FunSkyBridge.onThemeColorChanged(activeColor);
            }

            var bg = '';
            if (document.body) {
              bg = window.getComputedStyle(document.body).backgroundColor || '';
            }
            if (!bg || bg === 'transparent' || bg === 'rgba(0, 0, 0, 0)') {
              bg = window.getComputedStyle(document.documentElement).backgroundColor || '';
            }
            if (window.FunSkyBridge && window.FunSkyBridge.onPageBgColorChanged) {
              window.FunSkyBridge.onPageBgColorChanged(bg);
            }
          } catch (e) {}
        }

        readColors();

        if (!window.__funskyThemeObserver) {
          window.__funskyThemeObserver = new MutationObserver(function() {
            readColors();
          });
          if (document.head) {
            window.__funskyThemeObserver.observe(document.head, {
              childList: true,
              subtree: true,
              attributes: true,
              attributeFilter: ['content', 'media', 'name']
            });
          }
          if (window.matchMedia) {
            try {
              window.matchMedia('(prefers-color-scheme: dark)').addEventListener('change', readColors);
            } catch (e) {}
          }
        }

        if (!window.__funskyDownloadHooked) {
          window.__funskyDownloadHooked = true;
          document.addEventListener('click', function(e) {
            try {
              var a = e.target && e.target.closest ? e.target.closest('a[download], a[href^="blob:"]') : null;
              if (a) {
                window.__funskyLastDownload = {
                  href: a.href || '',
                  name: a.getAttribute('download') || ''
                };
              }
            } catch (err) {}
          }, true);

          var origClick = HTMLAnchorElement.prototype.click;
          HTMLAnchorElement.prototype.click = function() {
            try {
              if (this.hasAttribute('download') || (this.href && this.href.indexOf('blob:') === 0)) {
                window.__funskyLastDownload = {
                  href: this.href || '',
                  name: this.getAttribute('download') || ''
                };
              }
            } catch (err) {}
            return origClick.apply(this, arguments);
          };

          window.__funskyDownloadBlob = function(blobUrl, fallbackName, mimeType) {
            var chosenName = fallbackName || '';
            try {
              if (window.__funskyLastDownload && window.__funskyLastDownload.href === blobUrl && window.__funskyLastDownload.name) {
                chosenName = window.__funskyLastDownload.name;
              }
            } catch (err) {}
            fetch(blobUrl)
              .then(function(resp) { return resp.blob(); })
              .then(function(blob) {
                var reader = new FileReader();
                reader.onloadend = function() {
                  if (window.FunSkyBridge && window.FunSkyBridge.saveBase64File && reader.result) {
                    window.FunSkyBridge.saveBase64File(reader.result, chosenName, blob.type || mimeType || '');
                  }
                };
                reader.readAsDataURL(blob);
              })
              .catch(function() {});
          };
        }

        if (!window.__funskyKeyboardScrollHooked) {
          window.__funskyKeyboardScrollHooked = true;
          var lastInnerHeight = window.innerHeight;
          function ensureFocusedInputVisible() {
            try {
              var el = document.activeElement;
              if (!el) return;
              var tag = (el.tagName || '').toUpperCase();
              var isEditable = tag === 'TEXTAREA' || tag === 'SELECT' || el.isContentEditable ||
                (tag === 'INPUT' && ['button','submit','reset','checkbox','radio','hidden','file'].indexOf((el.type || 'text').toLowerCase()) === -1);
              if (!isEditable) return;
              var rect = el.getBoundingClientRect();
              if (rect.bottom > window.innerHeight - 16 || rect.top < 16) {
                el.scrollIntoView({ behavior: 'smooth', block: 'center', inline: 'nearest' });
              }
            } catch (e) {}
          }
          window.addEventListener('resize', function() {
            var currentHeight = window.innerHeight;
            var shrunk = currentHeight < lastInnerHeight - 40;
            lastInnerHeight = currentHeight;
            if (shrunk) {
              setTimeout(ensureFocusedInputVisible, 40);
            }
          });
          document.addEventListener('focusin', function() {
            setTimeout(ensureFocusedInputVisible, 140);
          }, true);
        }
      })();
      """.trimIndent()
    }
  }
}
