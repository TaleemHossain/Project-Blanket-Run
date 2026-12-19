import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import * as maplibregl from 'maplibre-gl';
import 'maplibre-gl/dist/maplibre-gl.css';
import workerUrl from 'maplibre-gl/dist/maplibre-gl-worker.mjs?worker&url';
import { api, loadAuth, saveAuth, uploadImage } from './api';
import { createStompClient } from './ws';
import './style.css';

maplibregl.setWorkerUrl(workerUrl);

<<<<<<< Updated upstream
=======
// -----------------------------------------------------------------------------
// Map configuration
// -----------------------------------------------------------------------------

>>>>>>> Stashed changes
const mapApiKey = import.meta.env.VITE_LOCATION_API_KEY;
const locationRegion = import.meta.env.VITE_LOCATION_REGION || 'ap-southeast-2';

// [longitude, latitude]. Used when the user has no saved location yet.
const DEFAULT_CENTER = [151.2093, -33.8688];

// Keep this the same as the password rule in the backend.
const PASSWORD_MIN_LENGTH = 6;

// Used when no Amazon Location key is set, so the map still works in development.
const FALLBACK_MAP_STYLE = {
  version: 8,
  sources: {
    osm: {
      type: 'raster',
      tiles: ['https://tile.openstreetmap.org/{z}/{x}/{y}.png'],
      tileSize: 256,
      attribution: '© OpenStreetMap contributors',
    },
  },
  layers: [{ id: 'osm', type: 'raster', source: 'osm' }],
};

const getMapStyle = () =>
  mapApiKey
<<<<<<< Updated upstream
    ? `https://maps.geo.${mapRegion}.amazonaws.com/v2/styles/Hybrid/descriptor?key=${mapApiKey}`
=======
    ? `https://maps.geo.${locationRegion}.amazonaws.com/v2/styles/Hybrid/descriptor?key=${mapApiKey}`
>>>>>>> Stashed changes
    : FALLBACK_MAP_STYLE;

// -----------------------------------------------------------------------------
// Small helpers
// -----------------------------------------------------------------------------

const humanize = (value = '') => value.replace(/_/g, ' ');

function volunteerDeliveryLabel(status) {
  switch (status) {
    case 'PENDING_APPROVAL':
      return 'Awaiting organizer approval';
    case 'PENDING_DELIVERY':
      return 'Accepted · Out for delivery';
    case 'REJECTED':
      return 'Declined by organizer';
    case 'COMPLETED':
      return 'Delivered';
    default:
      return humanize(status);
  }
}

function volunteerClaimLabel(status) {
  switch (status) {
    case 'PENDING_APPROVAL':
      return 'Awaiting your approval';
    case 'APPROVED_PENDING_DELIVERY':
      return 'Accepted · Out for delivery';
    case 'COMPLETED':
      return 'Delivered';
    case 'REJECTED':
      return 'Declined';
    default:
      return humanize(status);
  }
}

function organizerClaimLabel(status) {
  switch (status) {
    case 'PENDING_APPROVAL':
      return 'Awaiting volunteer approval';
    case 'APPROVED_PENDING_DELIVERY':
      return 'Approved · Out for delivery';
    case 'COMPLETED':
      return 'Delivered';
    default:
      return humanize(status);
  }
}

// -----------------------------------------------------------------------------
// Shared UI elements
// -----------------------------------------------------------------------------

const iconPaths = {
  pin: (
    <>
      <path d="M20 10c0 5-8 12-8 12S4 15 4 10a8 8 0 1 1 16 0Z" />
      <circle cx="12" cy="10" r="2.5" />
    </>
  ),
  box: (
    <>
      <path d="m4 7 8-4 8 4v10l-8 4-8-4z" />
      <path d="m4 7 8 4 8-4M12 11v10" />
    </>
  ),
  chat: (
    <>
      <path d="M21 11.5a8.5 8.5 0 0 1-9 8.5 9 9 0 0 1-4-.9L3 21l1.8-4.1A8.2 8.2 0 0 1 3 11.5 8.5 8.5 0 0 1 12 3a8.5 8.5 0 0 1 9 8.5Z" />
      <path d="M8 12h.01M12 12h.01M16 12h.01" />
    </>
  ),
  user: (
    <>
      <circle cx="12" cy="8" r="4" />
      <path d="M4 21a8 8 0 0 1 16 0" />
    </>
  ),
  close: <path d="m18 6-12 12M6 6l12 12" />,
  plus: <path d="M12 5v14M5 12h14" />,
  arrow: (
    <>
      <path d="M5 12h14" />
      <path d="m13 6 6 6-6 6" />
    </>
  ),
  clock: (
    <>
      <circle cx="12" cy="12" r="9" />
      <path d="M12 7v5l3 2" />
    </>
  ),
  heart: <path d="M20.8 8.7c0 5.1-8.8 10-8.8 10S3.2 13.8 3.2 8.7A4.7 4.7 0 0 1 12 6a4.7 4.7 0 0 1 8.8 2.7Z" />,
};

function Icon({ name, size = 18 }) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.7"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      {iconPaths[name]}
    </svg>
  );
}

function ThemeToggle({ theme, onToggle }) {
  const isDayTheme = theme === 'day';

  return (
    <button
      className="theme-toggle"
      type="button"
      onClick={onToggle}
      aria-label={`Switch to ${isDayTheme ? 'night' : 'day'} theme`}
    >
      <span>{isDayTheme ? '☾' : '☀'}</span>
      {isDayTheme ? 'Night' : 'Day'}
    </button>
  );
}

function SectionIntro({ title, subtitle, action }) {
  return (
    <div className="section-intro">
      <div>
        <h3>{title}</h3>
        <p>{subtitle}</p>
      </div>
      {action}
    </div>
  );
}

// Loads a private image from the backend (needs the login token) and shows it.
function AuthImage({ objectKey, alt }) {
  const [src, setSrc] = useState(null);

  useEffect(() => {
    if (!objectKey) return undefined;
    let active = true;
    let revokeUrl = null;

    api
      .fetchImageObjectUrl(objectKey)
      .then((res) => {
        if (!active) {
          if (res.revoke) URL.revokeObjectURL(res.src);
          return;
        }
        if (res.revoke) revokeUrl = res.src;
        setSrc(res.src);
      })
      .catch(() => {});

    return () => {
      active = false;
      if (revokeUrl) URL.revokeObjectURL(revokeUrl);
    };
  }, [objectKey]);

  if (!src) return null;

  return (
    <img
      src={src}
      alt={alt || 'Uploaded photo'}
      style={{
        width: '72px',
        height: '72px',
        objectFit: 'cover',
        borderRadius: '10px',
        border: '1px solid rgba(0,0,0,0.08)',
      }}
    />
  );
}

function ImageStrip({ keys, alt, marginBottom = '10px' }) {
  if (!keys?.length) return null;
  return (
    <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', marginBottom }}>
      {keys.map((key) => (
        <AuthImage key={key} objectKey={key} alt={alt} />
      ))}
    </div>
  );
}

// -----------------------------------------------------------------------------
// Location picker (used on the register form)
// -----------------------------------------------------------------------------

// Search for a place, adjust the center pin, and confirm its coordinates.
// The parent owns the text (`value`) because it is sent to the backend.
function LocationPicker({ value, selectedLocation, onTextChange, onConfirm }) {
  const mapContainerRef = useRef(null);
  const mapRef = useRef(null);

  const [suggestions, setSuggestions] = useState([]);
  const [suggestionError, setSuggestionError] = useState('');
  const [showSuggestions, setShowSuggestions] = useState(false);
  const [candidateLabel, setCandidateLabel] = useState('');
  const [mapOpen, setMapOpen] = useState(false);
  const [mapStart, setMapStart] = useState(
    selectedLocation
      ? [selectedLocation.longitude, selectedLocation.latitude]
      : DEFAULT_CENTER,
  );
  const [mapCenter, setMapCenter] = useState(selectedLocation);
  const searchBiasRef = useRef(mapStart);

  function chooseCurrentLocation() {
    setSuggestionError('');

    if (!navigator.geolocation) {
      setSuggestionError('Location is unavailable in this browser.');
      return;
    }

    navigator.geolocation.getCurrentPosition(
      ({ coords }) => {
        const position = [coords.longitude, coords.latitude];

        setCandidateLabel(value?.trim() || 'Current location');
        setMapStart(position);
        setMapCenter({ latitude: coords.latitude, longitude: coords.longitude });
        setShowSuggestions(false);
        setMapOpen(true);
        searchBiasRef.current = position;
      },
      () => setSuggestionError('Allow location access, or search for a place.'),
    );
  }

  // Ask Amazon Location for suggestions after the user pauses typing.
  useEffect(() => {
    const text = (value || '').trim();

    if (!mapApiKey || text.length < 3) {
      setSuggestions([]);
      setSuggestionError('');
      return undefined;
    }

    const controller = new AbortController();

    const timer = setTimeout(async () => {
      try {
        setSuggestionError('');

        const response = await fetch(
          `https://places.geo.${locationRegion}.amazonaws.com/v2/suggest?key=${encodeURIComponent(mapApiKey)}`,
          {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            signal: controller.signal,
            body: JSON.stringify({
              QueryText: text,
              MaxResults: 5,
              AdditionalFeatures: ['Core'],
              BiasPosition: searchBiasRef.current,
            }),
          },
        );

        const responseText = await response.text();
        const data = responseText ? JSON.parse(responseText) : {};

        if (!response.ok) {
          throw new Error(
            data.Message || data.message || `Search failed (${response.status})`,
          );
        }

        setSuggestions(data.ResultItems || []);
      } catch (error) {
        if (error.name !== 'AbortError') {
          setSuggestionError(error.message);
        }
      }
    }, 300);

    return () => {
      clearTimeout(timer);
      controller.abort();
    };
  }, [value]);

  // Open the mini-map around the selected suggestion.
  function chooseSuggestion(place) {
    const position = place.Place?.Position || place.Position;

    if (!position) {
      setSuggestionError('This suggestion has no map coordinates. Try another.');
      return;
    }

    onTextChange(place.Title);
    setSuggestions([]);
    setMapStart(position); // AWS coordinates are [longitude, latitude]
    setMapCenter({ longitude: position[0], latitude: position[1] });
    setMapOpen(true);
    setCandidateLabel(place.Title);
    setShowSuggestions(false);
  }

  // Create and clean up the MapLibre map when the mini-map opens/closes.
  useEffect(() => {
    if (!mapOpen || !mapContainerRef.current) return undefined;

    const map = new maplibregl.Map({
      container: mapContainerRef.current,
      style: getMapStyle(),
      center: mapStart,
      zoom: 15,
    });

    mapRef.current = map;
    map.addControl(new maplibregl.NavigationControl(), 'top-left');

    // The pin is fixed over the map. Moving the map changes the pin's location.
    map.on('moveend', () => {
      const center = map.getCenter();
      setMapCenter({ latitude: center.lat, longitude: center.lng });
    });

    return () => {
      map.remove();
      mapRef.current = null;
    };
  }, [mapOpen, mapStart]);

  function confirmLocation() {
    if (!mapRef.current) return;

    const center = mapRef.current.getCenter();
    const label = candidateLabel || value?.trim() || 'Selected location';

    onTextChange(label);
    onConfirm({ latitude: center.lat, longitude: center.lng, label });
    setMapOpen(false);
  }

  return (
    <div className="location-search-wrap">
      <div className="location-searchbar">
        <span className="location-search-icon">⌕</span>
        <input
          required
          value={value}
          onChange={(event) => {
            onTextChange(event.target.value);
            setShowSuggestions(true);
          }}
          onFocus={() => setShowSuggestions(true)}
          placeholder="Search for a place or address"
          aria-label="Search for a location"
        />
      </div>

      {showSuggestions && (
        <div className="location-suggestions">
          <button
            className="location-suggestion current-location-suggestion"
            type="button"
            onClick={chooseCurrentLocation}
          >
            <span className="location-suggestion-icon">⌖</span>
            <span>
              <b>Use my current location</b>
              <small>Find me on the map</small>
            </span>
          </button>

          {suggestions.map((place, index) => (
            <button
              className="location-suggestion"
              key={place.Place?.PlaceId || index}
              type="button"
              onClick={() => chooseSuggestion(place)}
            >
              <span className="location-suggestion-icon">⌕</span>
              <span>
                <b>{place.Title}</b>
                <small>{place.Place?.Address?.Label || 'Suggested place'}</small>
              </span>
            </button>
          ))}
        </div>
      )}

      {suggestionError && <p role="alert">{suggestionError}</p>}

      {selectedLocation && (
        <div className="confirmed-location">
          <Icon name="pin" size={16} />
          <span>
            <b>Location confirmed</b>
            <small>
              Latitude: {selectedLocation.latitude.toFixed(5)} · Longitude:{' '}
              {selectedLocation.longitude.toFixed(5)}
            </small>
          </span>
        </div>
      )}

      {mapOpen && (
        <div
          className="location-map-backdrop"
          onMouseDown={(event) => {
            if (event.target === event.currentTarget) setMapOpen(false);
          }}
        >
          <section
            className="location-map-popup"
            role="dialog"
            aria-modal="true"
            aria-label="Confirm your location"
          >
            <div className="location-map-square">
              <div ref={mapContainerRef} className="location-map-canvas" />
              <div className="location-center-pin" aria-hidden="true">📍</div>

              <div className="location-map-footer">
                <span>
                  {mapCenter
                    ? `${mapCenter.latitude.toFixed(5)}, ${mapCenter.longitude.toFixed(5)}`
                    : 'Move the map to adjust the pin'}
                </span>
                <button type="button" onClick={confirmLocation}>
                  Confirm location
                </button>
              </div>
            </div>
          </section>
        </div>
      )}
    </div>
  );
}

// -----------------------------------------------------------------------------
// Authentication screen (sign in, create account, email verification)
// -----------------------------------------------------------------------------

function AuthScreen({
  authMode,
  authRole,
  authForm,
  authBusy,
  notice,
  theme,
  selectedLocation,
  pendingVerification,
  verificationCode,
  onAuthModeChange,
  onAuthRoleChange,
  onFieldChange,
  onSubmit,
  onToggleTheme,
  onLocationConfirm,
  onVerificationCodeChange,
  onVerify,
  onResendCode,
  onBackToLogin,
}) {
  const isLogin = authMode === 'login';

  return (
    <div className={`auth-shell ${theme === 'night' ? 'theme-night' : ''}`}>
      <div className="auth-art">
        <a className="brand auth-brand" href="#home">
          <span className="brand-mark">
            <Icon name="heart" size={20} />
          </span>
          <span>
            blanket<span className="brand-light">run</span>
          </span>
        </a>

        <div className="auth-art-copy">
          <h1>
            Warmth is
            <br />
            better <em>shared.</em>
          </h1>
          <p>
            Bringing neighbors, volunteers, and local organizations together
            to make sure everyone has what they need.
          </p>
        </div>

        <div className="auth-art-footer">
          Made for neighbors, by neighbors <span>♡</span>
        </div>
      </div>

      <main className="auth-main">
        <div className="auth-form-wrap">
          <div className="auth-form-top">
            <div className="auth-mobile-brand">
              <span className="brand-mark">
                <Icon name="heart" size={20} />
              </span>
              <b>
                blanket<span className="brand-light">run</span>
              </b>
            </div>
            <ThemeToggle theme={theme} onToggle={onToggleTheme} />
          </div>

          {pendingVerification ? (
            <>
              <div className="auth-welcome">
                <h2>Verify your email.</h2>
                <p>
                  We sent a verification code to your email. (
                  {pendingVerification.email})
                </p>
              </div>

              <form className="auth-form" onSubmit={onVerify}>
                <label>
                  Verification code
                  <input
                    required
                    inputMode="numeric"
                    value={verificationCode}
                    onChange={(event) => onVerificationCodeChange(event.target.value)}
                    placeholder="Enter 6-digit code"
                  />
                </label>

                <button className="primary-button full auth-submit" disabled={authBusy}>
                  {authBusy ? 'Verifying...' : 'Verify email'}
                  <Icon name="arrow" size={16} />
                </button>

                <div
                  style={{
                    display: 'flex',
                    justifyContent: 'space-between',
                    alignItems: 'center',
                    marginTop: '6px',
                  }}
                >
                  <button
                    type="button"
                    className="text-button"
                    disabled={authBusy}
                    onClick={onResendCode}
                  >
                    Resend code
                  </button>
                  <button
                    type="button"
                    className="text-button"
                    disabled={authBusy}
                    onClick={onBackToLogin}
                  >
                    Back to sign in
                  </button>
                </div>
              </form>
            </>
          ) : (
            <>
              <div className="auth-welcome">
                <h2>
                  {isLogin ? 'Good to have you back.' : 'Let’s make a difference.'}
                </h2>
                <p>
                  {isLogin
                    ? 'Sign in to see how your community can help.'
                    : 'Create an account and find your place in the community.'}
                </p>
              </div>

              <div className="auth-tabs">
                <button
                  className={isLogin ? 'active' : ''}
                  type="button"
                  onClick={() => onAuthModeChange('login')}
                >
                  Sign in
                </button>
                <button
                  className={!isLogin ? 'active' : ''}
                  type="button"
                  onClick={() => onAuthModeChange('register')}
                >
                  Create account
                </button>
              </div>

              <form className="auth-form" onSubmit={onSubmit}>
                {!isLogin && (
                  <>
                    <label>
                      Your name
                      <input
                        required
                        value={authForm.name}
                        onChange={(event) => onFieldChange('name', event.target.value)}
                        placeholder="e.g. Akash Majumdar"
                      />
                    </label>
                    <label>
                      Phone number
                      <input
                        required
                        type="tel"
                        value={authForm.phone}
                        onChange={(event) => onFieldChange('phone', event.target.value)}
                        placeholder="9876543210"
                      />
                    </label>
                  </>
                )}

                <label>
                  Email address
                  <input
                    required
                    type="email"
                    value={authForm.email}
                    onChange={(event) => onFieldChange('email', event.target.value)}
                    placeholder="you@example.com"
                  />
                </label>
                <label>
                  Password
                  <input
                    required
                    type="password"
                    minLength={PASSWORD_MIN_LENGTH}
                    value={authForm.password}
                    onChange={(event) => onFieldChange('password', event.target.value)}
                    placeholder={`At least ${PASSWORD_MIN_LENGTH} characters`}
                  />
                </label>

                {!isLogin && (
                  <>
                    <LocationPicker
                      value={authForm.location}
                      selectedLocation={selectedLocation}
                      onTextChange={(text) => onFieldChange('location', text)}
                      onConfirm={onLocationConfirm}
                    />

                    <fieldset className="role-choice">
                      <legend>I’m joining as a...</legend>
                      <div>
                        <button
                          type="button"
                          className={authRole === 'Volunteer' ? 'selected' : ''}
                          onClick={() => onAuthRoleChange('Volunteer')}
                        >
                          <span className="role-choice-icon">♡</span>
                          <b>Volunteer</b>
                          <small>Share what you can</small>
                        </button>
                        <button
                          type="button"
                          className={authRole === 'Organizer' ? 'selected' : ''}
                          onClick={() => onAuthRoleChange('Organizer')}
                        >
                          <span className="role-choice-icon">✳</span>
                          <b>Organizer</b>
                          <small>Coordinate community needs</small>
                        </button>
                      </div>
                    </fieldset>
                  </>
                )}

                <button className="primary-button full auth-submit" disabled={authBusy}>
                  {authBusy
                    ? 'Please wait...'
                    : isLogin
                      ? 'Sign in'
                      : 'Create my account'}
                  <Icon name="arrow" size={16} />
                </button>
              </form>
            </>
          )}

          <p className="auth-terms">
            By continuing, you agree to help make your community a little
            warmer.
          </p>
        </div>
      </main>

      {notice && <div className="toast">✳ &nbsp;{notice}</div>}
    </div>
  );
}

// -----------------------------------------------------------------------------
// Map and dashboard panels
// -----------------------------------------------------------------------------

function MapArea({
  user,
  mapPins,
  totalUnread,
  onOpenChat,
  onLocateMe,
  onSelectPin,
  toast,
}) {
  const mapContainerRef = useRef(null);
  const mapInstanceRef = useRef(null);
  const markersRef = useRef([]);

  const centerLng = user?.longitude ?? DEFAULT_CENTER[0];
  const centerLat = user?.latitude ?? DEFAULT_CENTER[1];
  const initialCenterRef = useRef([centerLng, centerLat]);

  // Create the map once.
  useEffect(() => {
    if (!mapContainerRef.current) return undefined;

    const map = new maplibregl.Map({
      container: mapContainerRef.current,
      style: getMapStyle(),
      center: initialCenterRef.current,
      zoom: 12,
    });

    mapInstanceRef.current = map;
    map.addControl(new maplibregl.NavigationControl(), 'top-left');
    map.on('error', (event) => {
      console.error('MapLibre map error:', event.error);
    });

    return () => {
      markersRef.current.forEach((marker) => marker.remove());
      markersRef.current = [];
      map.remove();
      mapInstanceRef.current = null;
    };
  }, []);

  // Move the existing map when the user's location changes (keeps the markers).
  useEffect(() => {
    mapInstanceRef.current?.flyTo({ center: [centerLng, centerLat], zoom: 14 });
  }, [centerLng, centerLat]);

  // Redraw markers whenever the pins change.
  useEffect(() => {
    const map = mapInstanceRef.current;
    if (!map) return;

    markersRef.current.forEach((marker) => marker.remove());
    markersRef.current = [];

    mapPins.forEach((pin) => {
      if (pin.latitude == null || pin.longitude == null) return;
      const position = [pin.longitude, pin.latitude];

      if (pin.isYou) {
        const youMarker = new maplibregl.Marker({ color: '#456d9b' })
          .setLngLat(position)
          .setPopup(new maplibregl.Popup().setText('You are here'))
          .addTo(map);
        markersRef.current.push(youMarker);
        return;
      }

      const markerElement = document.createElement('button');
      markerElement.type = 'button';
      markerElement.className = `maplibre-marker ${
        pin.role === 'ORGANIZER' ? 'organizer-marker' : 'volunteer-marker'
      }`;
      markerElement.setAttribute('aria-label', pin.name);

      const popupContent = document.createElement('div');
      const title = document.createElement('strong');
      const detail = document.createElement('p');
      title.textContent = pin.name;
      detail.textContent = `${pin.role === 'ORGANIZER' ? 'Organizer' : 'Volunteer'}${
        pin.distance ? ` · ${pin.distance}` : ''
      }`;
      popupContent.append(title, detail);

      const popup = new maplibregl.Popup({
        closeButton: false,
        closeOnClick: false,
        offset: 18,
      }).setDOMContent(popupContent);

      const marker = new maplibregl.Marker({
        element: markerElement,
        anchor: 'bottom',
      })
        .setLngLat(position)
        .addTo(map);

      markerElement.addEventListener('mouseenter', () => {
        popup.setLngLat(position).addTo(map);
      });
      markerElement.addEventListener('mouseleave', () => popup.remove());
      markerElement.addEventListener('click', () => {
        if (onSelectPin) {
          onSelectPin(pin);
        } else {
          toast(`${pin.name} (${pin.distance || 'nearby'})`);
        }
      });

      markersRef.current.push(marker);
    });
  }, [mapPins, onSelectPin, toast]);

  return (
    <div className="map-area">
      <div
        ref={mapContainerRef}
        className="map-canvas maplibre-canvas"
        aria-label="Community map"
      />

      <div className="map-legend" aria-label="Map legend">
        <span><i className="legend-dot volunteer-dot" /> Volunteers</span>
        <span><i className="legend-dot org-dot" /> Organizers</span>
        <span><i className="legend-dot you-dot" /> Your location</span>
      </div>

      <button className="locate-button" type="button" onClick={onLocateMe}>
        <Icon name="pin" />
        <span>My location</span>
      </button>

      <button className="floating-chat" type="button" onClick={onOpenChat}>
        <Icon name="chat" />
        <span>Messages</span>
        <i>{totalUnread}</i>
      </button>
    </div>
  );
}

function RequestCard({ request, onDetails, onClaim }) {
  return (
    <article className="request-card">
      <div className="card-topline">
        <span className={`org-avatar ${request.color || 'sage'}`}>
          {request.initials}
        </span>
        <span className="org-details">
          <b>{request.org}</b>
          <small>
            <Icon name="pin" size={12} />
            {request.distance} away
          </small>
        </span>
        <button
          className="more-button"
          type="button"
          onClick={() => onDetails(request)}
          aria-label="Request details"
        >
          ···
        </button>
      </div>

      <h4>{request.title}</h4>
      <p className="request-note">{request.note}</p>

      <ImageStrip keys={request.imageUrls} alt={request.title} />

      <div className="request-progress">
        <div className="progress-label">
          <span>
            <b>{request.amount}</b> still needed
          </span>
          <span>{request.original} requested</span>
        </div>
        <div className="progress-track">
          <span
            style={{
              width: `${Math.max(8, (1 - request.amount / request.original) * 100)}%`,
            }}
          />
        </div>
      </div>

      <div className="request-footer">
        <span className="location-label">
          <Icon name="pin" size={13} />
          {request.address}
        </span>
        <button
          className="primary-button small"
          type="button"
          onClick={() => onClaim(request)}
        >
          I can help <Icon name="arrow" size={14} />
        </button>
      </div>
    </article>
  );
}

function InventoryCard({ item, onRemove, onClaim, onMessage }) {
  return (
    <article className="inventory-card">
      <div className="item-illustration">{item.icon || '▰'}</div>
      <div className="inventory-info">
        <h4>{item.title}</h4>
        <p>
          {item.amount} {item.unit} · {item.location}
        </p>
        <small>{item.note}</small>

        {(onClaim || onMessage) && (
          <div style={{ display: 'flex', gap: '10px' }}>
            {onClaim && (
              <button
                className="text-button claim-inventory"
                type="button"
                onClick={() => onClaim(item)}
              >
                Ask to claim <Icon name="arrow" size={14} />
              </button>
            )}
            {onMessage && (
              <button
                className="text-button claim-inventory"
                type="button"
                onClick={() => onMessage(item)}
              >
                Message
              </button>
            )}
          </div>
        )}
      </div>

      {onRemove && (
        <button
          className="more-button"
          type="button"
          onClick={() => onRemove(item)}
          aria-label={`Remove ${item.title}`}
        >
          ✕
        </button>
      )}
    </article>
  );
}

// Role-specific tabs for requests, offers, claims and inventory.
function ActivityPanel({
  isOrganizer,
  panel,
  setPanel,
  tabs,
  requests,
  inventory,
  deliveries,
  claims,
  onRefresh,
  onDetails,
  onClaimRequest,
  onCreateModal,
  onDeleteInventory,
  onAskClaimInventory,
  onMessageUser,
  onApproveOffer,
  onRejectOffer,
  onWithdrawDelivery,
  onMarkDelivered,
  onApproveClaim,
  onRejectClaim,
  onMarkClaimDelivered,
}) {
  return (
    <aside className="activity-panel">
      <div className="panel-head">
        <div>
          <div className="eyebrow">YOUR COMMUNITY</div>
          <h2>{isOrganizer ? 'Organizer Desk' : 'Volunteer Desk'}</h2>
        </div>
        <button
          className="icon-button search-button"
          type="button"
          aria-label="Refresh"
          onClick={onRefresh}
        >
          <span>↻</span>
        </button>
      </div>

      <div className="panel-tabs">
        {tabs.map((tab) => (
          <button
            key={tab}
            className={panel === tab ? 'active' : ''}
            type="button"
            onClick={() => setPanel(tab)}
          >
            {tab}
            {tab === 'Requests' && !isOrganizer && <i>{requests.length}</i>}
          </button>
        ))}
      </div>

      <div className="panel-content">
        {/* Volunteer: request feed */}
        {panel === 'Requests' && !isOrganizer && (
          <>
            <SectionIntro
              title="Needs near you"
              subtitle="Small acts, big warmth."
              action={
                <button className="text-button" type="button" onClick={onRefresh}>
                  Refresh <Icon name="arrow" size={14} />
                </button>
              }
            />
            {requests.map((request) => (
              <RequestCard
                key={request.id}
                request={request}
                onDetails={onDetails}
                onClaim={onClaimRequest}
              />
            ))}
          </>
        )}

        {/* Volunteer: my offers + incoming inventory claims */}
        {panel === 'My offers' && !isOrganizer && (
          <>
            <SectionIntro
              title="Your offers"
              subtitle="Every delivery makes a difference."
            />
            {deliveries.length > 0 ? (
              deliveries.map((delivery) => (
                <article
                  className="request-card offer-card"
                  key={delivery.deliveryId}
                >
                  <div className="offer-status">
                    <span className="status-dot" />
                    {volunteerDeliveryLabel(delivery.status)}
                  </div>
                  <h4>{delivery.title}</h4>
                  <p className="request-note">
                    {delivery.org} · {delivery.amount} items offered
                  </p>

                  {delivery.code && (
                    <div className="confirm-code">
                      <small>YOUR DELIVERY CODE</small>
                      <b>{delivery.code}</b>
                      <span>Share with the organizer when you deliver.</span>
                    </div>
                  )}

                  {(delivery.status === 'PENDING_APPROVAL' ||
                    delivery.status === 'PENDING_DELIVERY') && (
                    <button
                      className="text-button"
                      type="button"
                      onClick={() => onWithdrawDelivery(delivery.deliveryId)}
                    >
                      Withdraw offer <Icon name="arrow" size={14} />
                    </button>
                  )}
                </article>
              ))
            ) : (
              <div className="empty-state">
                <span>♡</span>
                <h3>No offers yet</h3>
                <p>
                  When you offer to help with a request, you’ll find it here.
                </p>
                <button
                  className="text-button"
                  type="button"
                  onClick={() => setPanel('Requests')}
                >
                  Explore requests <Icon name="arrow" size={14} />
                </button>
              </div>
            )}

            {claims.length > 0 && (
              <>
                <SectionIntro
                  title="Incoming inventory claims"
                  subtitle="Organizers requesting your items."
                />
                {claims.map((claim) => (
                  <article
                    className="request-card offer-card"
                    key={claim.claimId}
                  >
                    <div className="offer-status">
                      <span className="status-dot" />
                      {volunteerClaimLabel(claim.status)}
                    </div>
                    <h4>{claim.title}</h4>
                    <p className="request-note">{claim.amount} items claimed</p>
                    {claim.status === 'PENDING_APPROVAL' && (
                      <div className="request-footer">
                        <button
                          className="text-button"
                          type="button"
                          onClick={() => onRejectClaim(claim.claimId)}
                        >
                          Decline
                        </button>
                        <button
                          className="primary-button small"
                          type="button"
                          onClick={() => onApproveClaim(claim.claimId)}
                        >
                          Approve
                        </button>
                      </div>
                    )}
                  </article>
                ))}
              </>
            )}
          </>
        )}

        {/* Volunteer: inventory */}
        {panel === 'My inventory' && !isOrganizer && (
          <>
            <SectionIntro
              title="Your inventory"
              subtitle="Things you’re ready to share."
              action={
                <button
                  className="round-add"
                  type="button"
                  onClick={() => onCreateModal('addInventory')}
                  aria-label="Add inventory"
                >
                  <Icon name="plus" size={17} />
                </button>
              }
            />
            {inventory.map((item) => (
              <InventoryCard
                key={item.id}
                item={item}
                onRemove={(selected) => onDeleteInventory(selected.id)}
              />
            ))}
          </>
        )}

        {/* Organizer: request management */}
        {panel === 'My requests' && isOrganizer && (
          <>
            <SectionIntro
              title="Your requests"
              subtitle="Keep track of your community needs."
              action={
                <button
                  className="round-add"
                  type="button"
                  onClick={() => onCreateModal('newRequest')}
                  aria-label="Create request"
                >
                  <Icon name="plus" size={17} />
                </button>
              }
            />
            {requests.map((request) => (
              <article className="request-card" key={request.id}>
                <div className="offer-status">
                  <span className="status-dot" />
                  {request.status ? humanize(request.status) : 'Collecting help'}
                </div>
                <h4>{request.title}</h4>
                <p className="request-note">
                  {request.amount} of {request.original} still needed ·{' '}
                  {request.address}
                </p>
                <div className="request-footer">
                  <span className="location-label">{request.address}</span>
                  <button
                    className="text-button"
                    type="button"
                    onClick={() => onDetails(request)}
                  >
                    Details <Icon name="arrow" size={14} />
                  </button>
                </div>
              </article>
            ))}
            <button
              className="outline-button wide"
              type="button"
              onClick={() => onCreateModal('newRequest')}
            >
              <Icon name="plus" size={16} />
              Post a new request
            </button>
          </>
        )}

        {/* Organizer: volunteer inventory nearby */}
        {panel === 'Nearby inventory' && isOrganizer && (
          <>
            <SectionIntro
              title="Available nearby"
              subtitle="Community items ready to share."
            />
            {inventory.map((item) => (
              <InventoryCard
                key={item.id}
                item={item}
                onClaim={onAskClaimInventory}
                onMessage={(selected) => onMessageUser(selected.volunteerId)}
              />
            ))}
          </>
        )}

        {/* Organizer: deliveries and claims in progress */}
        {panel === 'Ongoing' && isOrganizer && (
          <>
            {deliveries.length === 0 && claims.length === 0 ? (
              <div className="empty-state">
                <span>✳</span>
                <h3>Deliveries in motion</h3>
                <p>
                  Once volunteers accept your request, their delivery updates
                  will show here.
                </p>
                <button
                  className="text-button"
                  type="button"
                  onClick={() => setPanel('My requests')}
                >
                  Back to requests <Icon name="arrow" size={14} />
                </button>
              </div>
            ) : (
              <>
                {deliveries.map((delivery) => (
                  <article
                    className="request-card offer-card"
                    key={delivery.deliveryId}
                  >
                    <div className="offer-status">
                      <span className="status-dot" />
                      {delivery.status === 'PENDING_APPROVAL'
                        ? 'Incoming volunteer offer'
                        : 'Accepted · Out for delivery'}
                    </div>
                    <h4>
                      {delivery.title} ({delivery.amount} items)
                    </h4>
                    <p className="request-note">
                      <b>{delivery.volunteerName || 'Volunteer'}</b>
                      {delivery.volunteerLocation
                        ? ` · ${delivery.volunteerLocation}`
                        : ''}
                      {delivery.volunteerPhone ? ` · ${delivery.volunteerPhone}` : ''}
                    </p>
                    {delivery.status === 'PENDING_APPROVAL' ? (
                      <div className="request-footer">
                        <button
                          className="text-button"
                          type="button"
                          onClick={() => onRejectOffer(delivery.deliveryId)}
                        >
                          Decline
                        </button>
                        <button
                          className="primary-button small"
                          type="button"
                          onClick={() => onApproveOffer(delivery.deliveryId)}
                        >
                          Accept
                        </button>
                      </div>
                    ) : (
                      <div className="request-footer">
                        <button
                          className="text-button"
                          type="button"
                          onClick={() => onMessageUser(delivery.volunteerId)}
                        >
                          Message
                        </button>
                        <button
                          className="primary-button small"
                          type="button"
                          onClick={() => onMarkDelivered(delivery.deliveryId)}
                        >
                          Mark delivered
                        </button>
                      </div>
                    )}
                  </article>
                ))}

                {claims.map((claim) => (
                  <article
                    className="request-card offer-card"
                    key={claim.claimId}
                  >
                    <div className="offer-status">
                      <span className="status-dot" />
                      {organizerClaimLabel(claim.status)}
                    </div>
                    <h4>{claim.title}</h4>
                    <p className="request-note">{claim.amount} items claimed</p>
                    {claim.status === 'APPROVED_PENDING_DELIVERY' && (
                      <div className="request-footer">
                        <button
                          className="primary-button small"
                          type="button"
                          onClick={() => onMarkClaimDelivered(claim.claimId)}
                        >
                          Mark delivered
                        </button>
                      </div>
                    )}
                  </article>
                ))}
              </>
            )}
          </>
        )}
      </div>
    </aside>
  );
}

// -----------------------------------------------------------------------------
// Drawers and modal dialogs
// -----------------------------------------------------------------------------

function ProfileDrawer({ user, roleLabel, onClose, onSignOut, onEdit }) {
  return (
    <>
      <button
        className="scrim"
        type="button"
        onClick={onClose}
        aria-label="Close profile"
      />
      <aside className="profile-drawer">
        <div className="drawer-head">
          <div>
            <span className="eyebrow">YOUR ACCOUNT</span>
            <h2>Your profile</h2>
          </div>
          <button
            className="icon-button"
            type="button"
            onClick={onClose}
            aria-label="Close"
          >
            <Icon name="close" />
          </button>
        </div>

        <div className="profile-hero">
          <span className="avatar-large">{user.initials}</span>
          <h3>{user.name}</h3>
          <p>
            {roleLabel} · {user.location}
          </p>
          <button className="outline-button" type="button" onClick={onEdit}>
            Edit profile
          </button>
        </div>

        <div className="profile-fields">
          <div>
            <small>EMAIL ADDRESS</small>
            <b>{user.email}</b>
          </div>
          <div>
            <small>PHONE NUMBER</small>
            <b>{user.phone}</b>
          </div>
          <div>
            <small>YOUR LOCATION</small>
            <b>
              <Icon name="pin" size={14} /> {user.location}
            </b>
          </div>
          <div>
            <small>ACCOUNT TYPE</small>
            <b>{roleLabel}</b>
          </div>
        </div>

        <button className="signout-button" type="button" onClick={onSignOut}>
          Sign out
        </button>
      </aside>
    </>
  );
}

function ChatDrawer({
  user,
  conversations,
  contacts,
  activeConvId,
  activeConversation,
  messages,
  totalUnread,
  chatText,
  onChatTextChange,
  onClose,
  onSend,
  onSelectConversation,
  onStartChat,
}) {
  return (
    <>
      <button
        className="scrim"
        type="button"
        onClick={onClose}
        aria-label="Close messages"
      />
      <section className="chat-drawer">
        <div className="drawer-head">
          <div>
            <span className="eyebrow">YOUR INBOX</span>
            <h2>
              Messages <span className="inbox-count">{totalUnread}</span>
            </h2>
          </div>
          <button
            className="icon-button"
            type="button"
            onClick={onClose}
            aria-label="Close"
          >
            <Icon name="close" />
          </button>
        </div>

        <div className="chat-list">
          {conversations.map((conversation) => (
            <button
              key={conversation.conversationId}
              className={`chat-person ${
                conversation.conversationId === activeConvId ? 'active-chat' : ''
              }`}
              type="button"
              onClick={() => onSelectConversation(conversation.conversationId)}
            >
              <span className={`org-avatar ${conversation.otherUserColor || 'sage'}`}>
                {conversation.otherUserInitials}
              </span>
              <span>
                <b>{conversation.otherUserName}</b>
                <small>{conversation.lastMessage || 'Start chatting...'}</small>
              </span>
              <time>
                {conversation.unreadCount > 0 ? `${conversation.unreadCount} new` : ''}
              </time>
            </button>
          ))}

          {contacts.map((person) => (
            <button
              key={person.userId}
              className="chat-person"
              type="button"
              onClick={() => onStartChat(person.userId)}
            >
              <span className={`org-avatar ${person.role === 'ORGANIZER' ? 'rose' : 'sage'}`}>
                {person.initials}
              </span>
              <span>
                <b>{person.name}</b>
                <small>
                  {person.role === 'ORGANIZER' ? 'Organizer' : 'Volunteer'} · Click to chat
                </small>
              </span>
              <time>+</time>
            </button>
          ))}

          {conversations.length === 0 && contacts.length === 0 && (
            <p style={{ padding: '12px', opacity: 0.7 }}>
              No community members available yet.
            </p>
          )}
        </div>

        {activeConversation && (
          <div className="chat-thread-head">
            <span className={`org-avatar ${activeConversation.otherUserColor || 'sage'}`}>
              {activeConversation.otherUserInitials}
            </span>
            <span>
              <b>{activeConversation.otherUserName}</b>
              <small>
                <i className="status-dot" /> Real-time chat
              </small>
            </span>
          </div>
        )}

        <div className="chat-thread">
          <div className="date-separator">MESSAGES</div>
          {messages.map((message) => (
            <div
              className={`message ${message.senderId === user.userId ? 'sent' : 'received'}`}
              key={message.messageId}
            >
              {message.content}
              <small>
                {new Date(message.createdAt).toLocaleTimeString([], {
                  hour: '2-digit',
                  minute: '2-digit',
                })}
              </small>
            </div>
          ))}
        </div>

        <form className="chat-compose" onSubmit={onSend}>
          <input
            value={chatText}
            onChange={(event) => onChatTextChange(event.target.value)}
            placeholder="Write a message..."
          />
          <button className="send-button" type="submit" aria-label="Send message">
            ↗
          </button>
        </form>
      </section>
    </>
  );
}

// "How many?" stepper used by both claim dialogs.
function AmountPicker({ label, availableText, max, amount, onChange }) {
  return (
    <div className="amount-picker">
      <div>
        <b>{label}</b>
        <small>{availableText}</small>
      </div>
      <div className="stepper">
        <button
          type="button"
          onClick={() => onChange(Math.max(1, Number(amount) - 1))}
        >
          −
        </button>
        <input
          type="number"
          min="1"
          max={max}
          value={amount}
          onChange={(event) =>
            onChange(Math.min(max, Math.max(1, Number(event.target.value))))
          }
        />
        <button
          type="button"
          onClick={() => onChange(Math.min(max, Number(amount) + 1))}
        >
          +
        </button>
      </div>
    </div>
  );
}

function CommunityModal({
  modal,
  user,
  isOrganizer,
  busy,
  activeRequest,
  activeInventory,
  amount,
  createForm,
  selectedFiles,
  editForm,
  onAmountChange,
  onCreateFormChange,
  onEditFormChange,
  onFilePick,
  onClaim,
  onClaimInventory,
  onAddRequest,
  onAddInventory,
  onSaveProfile,
  onCancelRequest,
  onMessageUser,
  onOpenClaim,
  onClose,
}) {
  const isClaimModal = modal === 'claim' || modal === 'claimInventory';

  const modalEyebrow = isClaimModal
    ? 'LEND A HAND'
    : modal === 'details'
      ? 'REQUEST DETAILS'
      : modal === 'editProfile'
        ? 'YOUR ACCOUNT'
        : 'COMMUNITY BOARD';

  const modalTitle =
    modal === 'claim'
      ? 'Offer to help'
      : modal === 'claimInventory'
        ? 'Request inventory'
        : modal === 'details'
          ? activeRequest?.title
          : modal === 'newRequest'
            ? 'Post a request'
            : modal === 'editProfile'
              ? 'Edit profile'
              : 'Add to inventory';

  return (
    <div
      className="modal-backdrop"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose();
      }}
    >
      <div className="modal-card">
        <div className="modal-head">
          <div>
            <span className="eyebrow">{modalEyebrow}</span>
            <h2>{modalTitle}</h2>
          </div>
          <button
            className="icon-button"
            type="button"
            onClick={onClose}
            aria-label="Close"
          >
            <Icon name="close" />
          </button>
        </div>

        {modal === 'claim' && activeRequest && (
          <>
            <p className="modal-copy">
              Let {activeRequest.org} know how many{' '}
              <b>{activeRequest.title.toLowerCase()}</b> you can provide. You’ll
              coordinate delivery directly with them.
            </p>

            <AmountPicker
              label="How many can you offer?"
              availableText={`${activeRequest.amount} still needed`}
              max={activeRequest.amount}
              amount={amount}
              onChange={onAmountChange}
            />

            <div className="privacy-note">
              <span>✳</span>
              <p>
                Your contact details will be shared with the organizer after
                they confirm your offer.
              </p>
            </div>

            <button
              className="primary-button full"
              type="button"
              disabled={busy}
              onClick={onClaim}
            >
              Send my offer <Icon name="arrow" size={16} />
            </button>
          </>
        )}

        {modal === 'claimInventory' && activeInventory && (
          <>
            <p className="modal-copy">
              Request <b>{activeInventory.title.toLowerCase()}</b> from this
              volunteer.
            </p>

            <AmountPicker
              label="How many do you need?"
              availableText={`${activeInventory.amount} available`}
              max={activeInventory.amount}
              amount={amount}
              onChange={onAmountChange}
            />

            <button
              className="primary-button full"
              type="button"
              disabled={busy}
              onClick={onClaimInventory}
            >
              Send claim request <Icon name="arrow" size={16} />
            </button>
          </>
        )}

        {modal === 'details' && activeRequest && (
          <>
            <div className="detail-org">
              <span className={`org-avatar ${activeRequest.color || 'sage'}`}>
                {activeRequest.initials}
              </span>
              <span>
                <b>{activeRequest.org}</b>
                <small>
                  <Icon name="pin" size={12} />
                  {activeRequest.distance} away · {activeRequest.address}
                </small>
              </span>
            </div>

            <p className="modal-copy">{activeRequest.note}</p>

            <ImageStrip
              keys={activeRequest.imageUrls}
              alt={activeRequest.title}
              marginBottom="12px"
            />

            <div className="request-progress detail-progress">
              <div className="progress-label">
                <span>
                  <b>{activeRequest.amount}</b> still needed
                </span>
                <span>{activeRequest.original} requested</span>
              </div>
              <div className="progress-track">
                <span
                  style={{
                    width: `${Math.max(
                      8,
                      (1 - activeRequest.amount / activeRequest.original) * 100,
                    )}%`,
                  }}
                />
              </div>
            </div>

            <div className="detail-contact">
              <Icon name="clock" />
              <span>Flexible drop-off times</span>
              <span>·</span>
              <span>{activeRequest.phone}</span>
            </div>

            {isOrganizer && activeRequest.organizerId === user.userId ? (
              <button
                className="outline-button wide"
                type="button"
                onClick={() => onCancelRequest(activeRequest.id)}
              >
                Cancel request
              </button>
            ) : (
              <div style={{ display: 'flex', gap: '8px' }}>
                <button
                  className="outline-button"
                  type="button"
                  onClick={() => onMessageUser(activeRequest.organizerId)}
                >
                  Message
                </button>
                {!isOrganizer && (
                  <button
                    className="primary-button full"
                    type="button"
                    onClick={() => onOpenClaim(activeRequest)}
                  >
                    I can help <Icon name="arrow" size={16} />
                  </button>
                )}
              </div>
            )}
          </>
        )}

        {(modal === 'newRequest' || modal === 'addInventory') && (
          <form
            className="create-form"
            onSubmit={modal === 'newRequest' ? onAddRequest : onAddInventory}
          >
            <p className="modal-copy">
              {modal === 'newRequest'
                ? 'Tell nearby volunteers what your organization needs.'
                : 'Let nearby organizations know what you can share.'}
            </p>

            <label>
              Item or resource
              <input
                required
                value={createForm.title}
                onChange={(event) => onCreateFormChange('title', event.target.value)}
                placeholder="e.g. Winter blankets"
              />
            </label>
            <label>
              Quantity
              <input
                required
                type="number"
                min="1"
                value={createForm.amount}
                onChange={(event) => onCreateFormChange('amount', event.target.value)}
                placeholder="How many?"
              />
            </label>
            <label>
              Note (optional)
              <textarea
                value={createForm.note}
                onChange={(event) => onCreateFormChange('note', event.target.value)}
                placeholder="Add a little more detail..."
                rows="3"
              />
            </label>

            <label className="upload-placeholder" style={{ cursor: 'pointer' }}>
              ＋
              <span>
                {selectedFiles.length
                  ? `${selectedFiles.length} image(s) selected`
                  : 'Add photos'}
                <small>Optional · up to 3 images (JPEG/PNG/WebP)</small>
              </span>
              <input
                type="file"
                multiple
                accept="image/jpeg,image/png,image/webp"
                onChange={onFilePick}
                style={{ display: 'none' }}
              />
            </label>

            <div className="privacy-note">
              <span>
                <Icon name="pin" size={16} />
              </span>
              <p>
                Your location and contact details will be visible to the
                community.
              </p>
            </div>

            <button className="primary-button full" disabled={busy}>
              {busy
                ? 'Saving...'
                : modal === 'newRequest'
                  ? 'Post request'
                  : 'Add to inventory'}
              <Icon name="arrow" size={16} />
            </button>
          </form>
        )}

        {modal === 'editProfile' && (
          <form className="create-form" onSubmit={onSaveProfile}>
            <label>
              Your name
              <input
                required
                value={editForm.name}
                onChange={(event) => onEditFormChange('name', event.target.value)}
              />
            </label>
            <label>
              Phone number
              <input
                required
                value={editForm.phone}
                onChange={(event) => onEditFormChange('phone', event.target.value)}
              />
            </label>
            <label>
              Location
              <input
                required
                value={editForm.location}
                onChange={(event) => onEditFormChange('location', event.target.value)}
              />
            </label>
            <button className="primary-button full" disabled={busy}>
              {busy ? 'Saving...' : 'Save profile'}
            </button>
          </form>
        )}
      </div>
    </div>
  );
}

// -----------------------------------------------------------------------------
// Main application
// -----------------------------------------------------------------------------

const EMPTY_CREATE_FORM = { title: '', amount: '', note: '' };
const EMPTY_AUTH_FORM = { name: '', phone: '', email: '', password: '', location: '' };

export default function App() {
  // Authentication and theme state.
  const [auth, setAuth] = useState(() => loadAuth());
  const [theme, setTheme] = useState(
    () => localStorage.getItem('blanket-run-theme') || 'day',
  );
  const [authMode, setAuthMode] = useState('login');
  const [authRole, setAuthRole] = useState('Volunteer');
  const [authForm, setAuthForm] = useState(EMPTY_AUTH_FORM);
  const [selectedLocation, setSelectedLocation] = useState(null);
  const [authBusy, setAuthBusy] = useState(false);
  const [pendingVerification, setPendingVerification] = useState(null);
  const [verificationCode, setVerificationCode] = useState('');

  // Community data from the backend.
  const [requests, setRequests] = useState([]);
  const [inventory, setInventory] = useState([]);
  const [deliveries, setDeliveries] = useState([]);
  const [claims, setClaims] = useState([]);
  const [mapData, setMapData] = useState(null);

  // Dashboard / UI state.
  const [panel, setPanel] = useState(() =>
    loadAuth()?.user?.role === 'ORGANIZER' ? 'My requests' : 'Requests',
  );
  const [profileOpen, setProfileOpen] = useState(false);
  const [chatOpen, setChatOpen] = useState(false);
  const [modal, setModal] = useState('');
  const [activeRequest, setActiveRequest] = useState(null);
  const [activeInventory, setActiveInventory] = useState(null);
  const [amount, setAmount] = useState(1);
  const [notice, setNotice] = useState('');
  const [busy, setBusy] = useState(false);

  // Create / edit form state.
  const [createForm, setCreateForm] = useState(EMPTY_CREATE_FORM);
  const [selectedFiles, setSelectedFiles] = useState([]);
  const [editForm, setEditForm] = useState({ name: '', phone: '', location: '' });

  // Chat state.
  const [conversations, setConversations] = useState([]);
  const [chatContacts, setChatContacts] = useState([]);
  const [activeConvId, setActiveConvId] = useState(null);
  const [chatMessages, setChatMessages] = useState([]);
  const [chatText, setChatText] = useState('');
  const stompRef = useRef(null);
  const activeConvRef = useRef(null);
  const toastTimerRef = useRef(null);

  const user = auth?.user || null;
  const userRef = useRef(user);
  const isOrganizer = user?.role === 'ORGANIZER';
  const roleLabel = isOrganizer ? 'Organizer' : 'Volunteer';

  useEffect(() => {
    localStorage.setItem('blanket-run-theme', theme);
  }, [theme]);

  useEffect(() => {
    activeConvRef.current = activeConvId;
  }, [activeConvId]);

  useEffect(() => {
    userRef.current = user;
  }, [user]);

  // Shared feedback helper. Must stay stable (useCallback) because effects depend on it.
  const toast = useCallback((message) => {
    setNotice(message);
    window.clearTimeout(toastTimerRef.current);
    toastTimerRef.current = window.setTimeout(() => setNotice(''), 3200);
  }, []);

  const toggleTheme = () => {
    setTheme((currentTheme) => (currentTheme === 'day' ? 'night' : 'day'));
  };

  // ---------------------------------------------------------------------------
  // Loading data
  // ---------------------------------------------------------------------------

  const loadDashboard = useCallback(
    async (currentUser) => {
      if (!currentUser) return;
      const organizerMode = currentUser.role === 'ORGANIZER';

      try {
        const [inboxList, contactsList, nearbyMap] = await Promise.all([
          api.getInbox().catch(() => []),
          api.getChatContacts().catch(() => []),
          api
            .getNearbyMap(currentUser.latitude, currentUser.longitude)
            .catch(() => null),
        ]);
        setConversations(inboxList);
        setChatContacts(contactsList);
        setMapData(nearbyMap);
        if (!activeConvRef.current && inboxList.length > 0) {
          setActiveConvId(inboxList[0].conversationId);
        }

        if (organizerMode) {
          const [myRequests, nearbyInventory, ongoingDeliveries, myClaims] =
            await Promise.all([
              api.getMyRequests().catch(() => []),
              api.getNearbyInventory().catch(() => []),
              api.getOngoingDeliveries().catch(() => []),
              api.getMyClaims().catch(() => []),
            ]);
          setRequests(myRequests);
          setInventory(nearbyInventory);
          setDeliveries(ongoingDeliveries);
          setClaims(myClaims);
        } else {
          const [pendingRequests, myOffers, myInventory, incomingClaims] =
            await Promise.all([
              api.getPendingRequests().catch(() => []),
              api.getMyDeliveries().catch(() => []),
              api.getMyInventory().catch(() => []),
              api.getIncomingClaims().catch(() => []),
            ]);
          setRequests(pendingRequests);
          setDeliveries(myOffers);
          setInventory(myInventory);
          setClaims(incomingClaims);
        }
      } catch (err) {
        toast(err.message || 'Could not load community data.');
      }
    },
    [toast],
  );

  // Check the stored login token when the app first opens.
  useEffect(() => {
    const stored = loadAuth();
    if (!stored?.accessToken) return;

    api
      .getMe()
      .then((me) => {
        const updated = { ...stored, user: me };
        saveAuth(updated);
        setAuth(updated);
        setPanel(me.role === 'ORGANIZER' ? 'My requests' : 'Requests');
        loadDashboard(me);
      })
      .catch(() => {
        saveAuth(null);
        setAuth(null);
      });
  }, [loadDashboard]);

  // Real-time connection (WebSocket / STOMP).
  const userId = user?.userId;
  useEffect(() => {
    if (!auth?.accessToken || !userId) return undefined;

    const client = createStompClient(auth.accessToken, {
      onMessage: (msg) => {
        if (msg.conversationId === activeConvRef.current) {
          setChatMessages((old) =>
            old.some((m) => m.messageId === msg.messageId) ? old : [...old, msg],
          );
        }
        api.getInbox().then(setConversations).catch(() => {});
      },
      onNotification: (notif) => {
        toast(notif.message || notif.title);
        loadDashboard(userRef.current);
      },
      onNewRequest: (req) => {
        if (userRef.current?.role === 'VOLUNTEER') {
          setRequests((old) =>
            old.some((r) => r.id === req.id) ? old : [req, ...old],
          );
          toast(`New request: ${req.title}`);
        }
      },
    });

    stompRef.current = client;
    return () => {
      client.deactivate();
      stompRef.current = null;
    };
  }, [auth?.accessToken, userId, loadDashboard, toast]);

  // Load messages when the active conversation changes or the chat opens.
  useEffect(() => {
    if (!chatOpen || !activeConvId || !auth?.accessToken) return;

    api
      .getMessages(activeConvId)
      .then((msgs) => {
        setChatMessages(msgs);
        api
          .markConversationRead(activeConvId)
          .then(() => api.getInbox().then(setConversations))
          .catch(() => {});
      })
      .catch((err) => toast(err.message));
  }, [chatOpen, activeConvId, auth?.accessToken, toast]);

  // ---------------------------------------------------------------------------
  // Authentication handlers
  // ---------------------------------------------------------------------------

  const updateAuthField = (field, value) => {
    setAuthForm((old) => ({ ...old, [field]: value }));
  };

  const handleAuthSubmit = async (event) => {
    event.preventDefault();

    if (authMode === 'register' && !selectedLocation) {
      toast('Choose and confirm your location first.');
      return;
    }

    setAuthBusy(true);
    try {
      let data;

      if (authMode === 'login') {
        data = await api.login({
          email: authForm.email,
          password: authForm.password,
        });
      } else {
        const payload = {
          name: authForm.name,
          phone: authForm.phone,
          email: authForm.email,
          password: authForm.password,
          location: authForm.location.trim() || selectedLocation.label,
          latitude: selectedLocation.latitude,
          longitude: selectedLocation.longitude,
          role: authRole,
        };
        data = await api.register(payload);

        if (data?.verificationRequired) {
          setPendingVerification({
            email: payload.email.trim().toLowerCase(),
            name: payload.name.trim(),
            phone: payload.phone.trim(),
            location: payload.location.trim(),
            latitude: payload.latitude,
            longitude: payload.longitude,
            role: payload.role,
          });
          setVerificationCode('');
          updateAuthField('password', '');
          toast('We sent a verification code to your email.');
          return;
        }
      }

      saveAuth(data);
      setAuth(data);
      setPanel(data.user.role === 'ORGANIZER' ? 'My requests' : 'Requests');
      updateAuthField('password', '');
      await loadDashboard(data.user);
    } catch (err) {
      toast(err.message || 'Authentication failed.');
    } finally {
      setAuthBusy(false);
    }
  };

  const handleVerifyEmail = async (event) => {
    event.preventDefault();
    if (!pendingVerification) return;

    setAuthBusy(true);
    try {
      await api.verifyEmail({
        ...pendingVerification,
        code: verificationCode.trim(),
      });
      updateAuthField('email', pendingVerification.email);
      updateAuthField('password', '');
      setPendingVerification(null);
      setVerificationCode('');
      setAuthMode('login');
      toast('Email verified successfully');
    } catch (err) {
      toast(err.message || 'Verification failed.');
    } finally {
      setAuthBusy(false);
    }
  };

  const handleResendCode = async () => {
    if (!pendingVerification) return;

    setAuthBusy(true);
    try {
      await api.resendCode(pendingVerification.email);
      toast('Verification code resent to your email.');
    } catch (err) {
      toast(err.message || 'Could not resend verification code.');
    } finally {
      setAuthBusy(false);
    }
  };

  const handleSignOut = async () => {
    try {
      if (auth?.refreshToken) {
        await api.logout(auth.refreshToken);
      }
    } catch {
      // Clear the local session regardless.
    }

    if (stompRef.current) {
      stompRef.current.deactivate();
      stompRef.current = null;
    }

    saveAuth(null);
    setAuth(null);
    setProfileOpen(false);
    setChatOpen(false);
    setModal('');
    setAuthMode('login');

    // Clear data so the next person who logs in never sees it.
    setRequests([]);
    setInventory([]);
    setDeliveries([]);
    setClaims([]);
    setMapData(null);
    setConversations([]);
    setChatContacts([]);
    setChatMessages([]);
    setActiveConvId(null);
    setAuthForm(EMPTY_AUTH_FORM);
    setSelectedLocation(null);
  };

  // ---------------------------------------------------------------------------
  // Requests, offers and inventory handlers
  // ---------------------------------------------------------------------------

  // Run an API call, show a success toast, then reload the dashboard.
  const runAction = async (action, successMessage) => {
    try {
      await action();
      toast(successMessage);
      await loadDashboard(user);
    } catch (err) {
      toast(err.message);
    }
  };

  const openClaim = (request) => {
    setActiveRequest(request);
    setAmount(1);
    setModal('claim');
  };

  const openDetails = (request) => {
    setActiveRequest(request);
    setModal('details');
  };

  const openCreateModal = (modalName) => {
    setCreateForm(EMPTY_CREATE_FORM);
    setSelectedFiles([]);
    setModal(modalName);
  };

  const openClaimInventory = (item) => {
    setActiveInventory(item);
    setAmount(1);
    setModal('claimInventory');
  };

  const updateCreateForm = (field, value) => {
    setCreateForm((old) => ({ ...old, [field]: value }));
  };

  const handleFilePick = (event) => {
    setSelectedFiles(Array.from(event.target.files || []).slice(0, 3));
  };

  const claimRequest = async () => {
    if (!activeRequest || amount < 1 || amount > activeRequest.amount) return;

    setBusy(true);
    try {
      await api.acceptRequest(activeRequest.id, Number(amount));
      setModal('');
      toast('Offer sent! Awaiting organizer approval.');
      await loadDashboard(user);
    } catch (err) {
      toast(err.message);
    } finally {
      setBusy(false);
    }
  };

  const uploadSelectedImages = async (folder) => {
    const imageUrls = [];
    for (const file of selectedFiles) {
      imageUrls.push(await uploadImage(file, folder));
    }
    return imageUrls;
  };

  const addRequest = async (event) => {
    event.preventDefault();
    if (!createForm.title.trim() || !createForm.amount) return;

    setBusy(true);
    try {
      const imageUrls = await uploadSelectedImages('requests');
      const res = await api.createRequest({
        title: createForm.title.trim(),
        original: Number(createForm.amount),
        note: createForm.note.trim() || undefined,
        imageUrls,
      });
      setCreateForm(EMPTY_CREATE_FORM);
      setSelectedFiles([]);
      setModal('');
      toast(`Request posted! Private PIN: ${res.privateReferenceCode}`);
      await loadDashboard(user);
    } catch (err) {
      toast(err.message);
    } finally {
      setBusy(false);
    }
  };

  const addInventory = async (event) => {
    event.preventDefault();
    if (!createForm.title.trim() || !createForm.amount) return;

    setBusy(true);
    try {
      const imageUrls = await uploadSelectedImages('inventory');
      await api.addInventory({
        title: createForm.title.trim(),
        amount: Number(createForm.amount),
        note: createForm.note.trim() || undefined,
        imageUrls,
      });
      setCreateForm(EMPTY_CREATE_FORM);
      setSelectedFiles([]);
      setModal('');
      toast('Item added to your inventory.');
      await loadDashboard(user);
    } catch (err) {
      toast(err.message);
    } finally {
      setBusy(false);
    }
  };

  const submitInventoryClaim = async () => {
    if (!activeInventory || amount < 1 || amount > activeInventory.amount) return;

    setBusy(true);
    try {
      await api.submitClaim(activeInventory.id, Number(amount));
      setModal('');
      toast('Claim request sent to the volunteer.');
      await loadDashboard(user);
    } catch (err) {
      toast(err.message);
    } finally {
      setBusy(false);
    }
  };

  const handleCancelRequest = async (requestId) => {
    try {
      await api.cancelRequest(requestId);
      setModal('');
      toast('Request cancelled.');
      await loadDashboard(user);
    } catch (err) {
      toast(err.message);
    }
  };

  const handleDeleteInventory = (id) =>
    runAction(() => api.deleteInventory(id), 'Item removed from inventory.');
  const handleApproveOffer = (id) =>
    runAction(() => api.approveDelivery(id), 'Offer accepted! Resources updated.');
  const handleRejectOffer = (id) =>
    runAction(() => api.rejectDelivery(id), 'Offer declined.');
  const handleWithdrawDelivery = (id) =>
    runAction(() => api.withdrawDelivery(id), 'Offer withdrawn and quantity restored.');
  const handleMarkDelivered = (id) =>
    runAction(() => api.deliverDelivery(id), 'Marked as delivered!');
  const handleApproveClaim = (id) =>
    runAction(() => api.approveClaim(id), 'Claim approved! Ready for delivery.');
  const handleRejectClaim = (id) =>
    runAction(() => api.rejectClaim(id), 'Claim declined.');
  const handleMarkClaimDelivered = (id) =>
    runAction(() => api.deliverClaim(id), 'Claim marked as delivered!');

  // ---------------------------------------------------------------------------
  // Profile and location handlers
  // ---------------------------------------------------------------------------

  const openEditProfile = () => {
    setEditForm({
      name: user.name || '',
      phone: user.phone || '',
      location: user.location || '',
    });
    setProfileOpen(false);
    setModal('editProfile');
  };

  const updateEditForm = (field, value) => {
    setEditForm((old) => ({ ...old, [field]: value }));
  };

  const saveProfile = async (event) => {
    event.preventDefault();
    setBusy(true);
    try {
      const updatedUser = await api.updateMe({
        name: editForm.name.trim(),
        phone: editForm.phone.trim(),
        location: editForm.location.trim(),
      });
      const updatedAuth = { ...auth, user: updatedUser };
      saveAuth(updatedAuth);
      setAuth(updatedAuth);
      setModal('');
      toast('Profile updated.');
    } catch (err) {
      toast(err.message);
    } finally {
      setBusy(false);
    }
  };

  const handleLocateMe = () => {
    const updateWithCoords = async (latitude, longitude) => {
      try {
        const updatedUser = await api.updateLocation({ latitude, longitude });
        const updatedAuth = { ...auth, user: updatedUser };
        saveAuth(updatedAuth);
        setAuth(updatedAuth);
        const nearby = await api.getNearbyMap(latitude, longitude);
        setMapData(nearby);
        toast('Location updated.');
      } catch (err) {
        toast(err.message);
      }
    };

    // If the browser cannot give a location, fall back to the saved one.
    const fallbackLat = user.latitude ?? DEFAULT_CENTER[1];
    const fallbackLng = user.longitude ?? DEFAULT_CENTER[0];

    if (navigator.geolocation) {
      navigator.geolocation.getCurrentPosition(
        (pos) => updateWithCoords(pos.coords.latitude, pos.coords.longitude),
        () => updateWithCoords(fallbackLat, fallbackLng),
      );
    } else {
      updateWithCoords(fallbackLat, fallbackLng);
    }
  };

  // ---------------------------------------------------------------------------
  // Chat handlers
  // ---------------------------------------------------------------------------

  const startChatWith = useCallback(
    async (recipientId) => {
      if (!recipientId || recipientId === userRef.current?.userId) return;

      try {
        const conv = await api.startConversation(recipientId);
        setModal('');
        setActiveConvId(conv.conversationId);
        setChatOpen(true);
        const [inbox, msgs] = await Promise.all([
          api.getInbox(),
          api.getMessages(conv.conversationId),
        ]);
        setConversations(inbox);
        setChatMessages(msgs);
      } catch (err) {
        toast(err.message);
      }
    },
    [toast],
  );

  const handleSelectPin = useCallback(
    (pin) => startChatWith(pin.id),
    [startChatWith],
  );

  const sendMessage = async (event) => {
    event.preventDefault();
    if (!chatText.trim() || !activeConvId) return;

    const text = chatText.trim();
    setChatText('');

    try {
      const sent = await api.sendMessageRest(activeConvId, text);
      setChatMessages((old) =>
        old.some((m) => m.messageId === sent.messageId) ? old : [...old, sent],
      );
      api.getInbox().then(setConversations).catch(() => {});
    } catch (err) {
      setChatText(text);
      toast(err.message);
    }
  };

  // ---------------------------------------------------------------------------
  // Derived data
  // ---------------------------------------------------------------------------

  const mapPins = useMemo(() => {
    if (!user) return [];

    const others = [
      ...(mapData?.volunteers || []).filter((p) => p.userId !== user.userId),
      ...(mapData?.organizers || []).filter((p) => p.userId !== user.userId),
    ];

    const pins = others.map((p) => ({
      id: p.userId,
      name: p.name,
      role: p.role,
      distance: p.distance,
      latitude: p.latitude,
      longitude: p.longitude,
      isYou: false,
    }));

    pins.push({
      id: user.userId,
      name: 'You',
      role: user.role,
      latitude: mapData?.centerLat ?? user.latitude ?? DEFAULT_CENTER[1],
      longitude: mapData?.centerLng ?? user.longitude ?? DEFAULT_CENTER[0],
      isYou: true,
    });

    return pins;
  }, [mapData, user]);

  const allChatContacts = useMemo(() => {
    if (!user) return [];

    const existingIds = new Set(conversations.map((c) => c.otherUserId));
    const source =
      chatContacts.length > 0
        ? chatContacts
        : [...(mapData?.volunteers || []), ...(mapData?.organizers || [])];

    return source.filter(
      (p) => p.userId !== user.userId && !existingIds.has(p.userId),
    );
  }, [chatContacts, mapData, conversations, user]);

  const totalUnread = conversations.reduce(
    (sum, c) => sum + (c.unreadCount || 0),
    0,
  );
  const activeConversation =
    conversations.find((c) => c.conversationId === activeConvId) ||
    conversations[0];
  const tabs = isOrganizer
    ? ['My requests', 'Nearby inventory', 'Ongoing']
    : ['Requests', 'My offers', 'My inventory'];

  // ---------------------------------------------------------------------------
  // Render
  // ---------------------------------------------------------------------------

  if (!user) {
    return (
      <AuthScreen
        authMode={authMode}
        authRole={authRole}
        authForm={authForm}
        authBusy={authBusy}
        notice={notice}
        theme={theme}
        selectedLocation={selectedLocation}
        pendingVerification={pendingVerification}
        verificationCode={verificationCode}
        onAuthModeChange={setAuthMode}
        onAuthRoleChange={setAuthRole}
        onFieldChange={updateAuthField}
        onSubmit={handleAuthSubmit}
        onToggleTheme={toggleTheme}
        onLocationConfirm={setSelectedLocation}
        onVerificationCodeChange={setVerificationCode}
        onVerify={handleVerifyEmail}
        onResendCode={handleResendCode}
        onBackToLogin={() => {
          setPendingVerification(null);
          setVerificationCode('');
          setAuthMode('login');
        }}
      />
    );
  }

  return (
    <div className={`app-shell ${theme === 'night' ? 'theme-night' : ''}`}>
      {/* Persistent navigation and account controls. */}
      <header className="topbar">
        <a className="brand" href="#home" aria-label="Blanket Run home">
          <span className="brand-mark">
            <Icon name="heart" size={20} />
          </span>
          <span>
            blanket<span className="brand-light">run</span>
          </span>
        </a>

        <div className="top-center">
          <span className="live-dot" /> Community map
          <span className="top-divider">/</span>
          <Icon name="pin" size={15} />
          <span>{user.location}</span>
        </div>

        <div className="top-actions">
          <span className="account-role">
            <i className="role-indicator" /> {roleLabel}
          </span>
          <ThemeToggle theme={theme} onToggle={toggleTheme} />
          <button
            className="avatar-button"
            type="button"
            onClick={() => setProfileOpen(true)}
            aria-label="Open profile"
          >
            {user.initials}
          </button>
        </div>
      </header>

      {/* Map and role-specific activity panel. */}
      <main className="workspace">
        <MapArea
          user={user}
          mapPins={mapPins}
          totalUnread={totalUnread}
          onOpenChat={() => setChatOpen(true)}
          onLocateMe={handleLocateMe}
          onSelectPin={handleSelectPin}
          toast={toast}
        />
        <ActivityPanel
          isOrganizer={isOrganizer}
          panel={panel}
          setPanel={setPanel}
          tabs={tabs}
          requests={requests}
          inventory={inventory}
          deliveries={deliveries}
          claims={claims}
          onRefresh={() => loadDashboard(user)}
          onDetails={openDetails}
          onClaimRequest={openClaim}
          onCreateModal={openCreateModal}
          onDeleteInventory={handleDeleteInventory}
          onAskClaimInventory={openClaimInventory}
          onMessageUser={startChatWith}
          onApproveOffer={handleApproveOffer}
          onRejectOffer={handleRejectOffer}
          onWithdrawDelivery={handleWithdrawDelivery}
          onMarkDelivered={handleMarkDelivered}
          onApproveClaim={handleApproveClaim}
          onRejectClaim={handleRejectClaim}
          onMarkClaimDelivered={handleMarkClaimDelivered}
        />
      </main>

      {/* Drawers and modal dialogs sit above the main workspace. */}
      {profileOpen && (
        <ProfileDrawer
          user={user}
          roleLabel={roleLabel}
          onClose={() => setProfileOpen(false)}
          onSignOut={handleSignOut}
          onEdit={openEditProfile}
        />
      )}

      {chatOpen && (
        <ChatDrawer
          user={user}
          conversations={conversations}
          contacts={allChatContacts}
          activeConvId={activeConvId}
          activeConversation={activeConversation}
          messages={chatMessages}
          totalUnread={totalUnread}
          chatText={chatText}
          onChatTextChange={setChatText}
          onClose={() => setChatOpen(false)}
          onSend={sendMessage}
          onSelectConversation={setActiveConvId}
          onStartChat={startChatWith}
        />
      )}

      {modal && (
        <CommunityModal
          modal={modal}
          user={user}
          isOrganizer={isOrganizer}
          busy={busy}
          activeRequest={activeRequest}
          activeInventory={activeInventory}
          amount={amount}
          createForm={createForm}
          selectedFiles={selectedFiles}
          editForm={editForm}
          onAmountChange={setAmount}
          onCreateFormChange={updateCreateForm}
          onEditFormChange={updateEditForm}
          onFilePick={handleFilePick}
          onClaim={claimRequest}
          onClaimInventory={submitInventoryClaim}
          onAddRequest={addRequest}
          onAddInventory={addInventory}
          onSaveProfile={saveProfile}
          onCancelRequest={handleCancelRequest}
          onMessageUser={startChatWith}
          onOpenClaim={openClaim}
          onClose={() => setModal('')}
        />
      )}

      {notice && <div className="toast">✳ &nbsp;{notice}</div>}
    </div>
  );
}