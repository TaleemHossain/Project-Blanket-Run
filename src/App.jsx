import { useEffect, useState, useRef } from 'react';
import './style.css';
import * as maplibregl from 'maplibre-gl';
import 'maplibre-gl/dist/maplibre-gl.css';
import workerUrl from 'maplibre-gl/dist/maplibre-gl-worker.mjs?worker&url';

maplibregl.setWorkerUrl(workerUrl);

// -----------------------------------------------------------------------------
// Map API
// -----------------------------------------------------------------------------

const mapApiKey = import.meta.env.VITE_LOCATION_API_KEY;
const region = import.meta.env.VITE_LOCATION_REGION;
const styleUrl = `https://maps.geo.${region}.amazonaws.com/v2/styles/Standard/descriptor?key=${mapApiKey}`;

// -----------------------------------------------------------------------------
// Demo data
// -----------------------------------------------------------------------------

const initialRequests = [
  {
    id: 1,
    title: 'Winter blankets',
    org: 'Harbor House',
    amount: 24,
    original: 40,
    distance: '1.2 mi',
    address: '18 Maple Street',
    note: 'We are preparing warm beds for families arriving this week.',
    initials: 'HH',
    color: 'rose',
    phone: '(555) 013-2048',
  },
  {
    id: 2,
    title: 'Warm jackets',
    org: 'Northside Community',
    amount: 12,
    original: 18,
    distance: '2.4 mi',
    address: '220 Oak Avenue',
    note: 'Adult and children’s coats are both welcome.',
    initials: 'NC',
    color: 'sage',
    phone: '(555) 018-3351',
  },
  {
    id: 3,
    title: 'Sleeping bags',
    org: 'Open Door Outreach',
    amount: 8,
    original: 8,
    distance: '3.1 mi',
    address: '5 River Walk',
    note: 'Any size or style helps. Thank you for showing up.',
    initials: 'OD',
    color: 'gold',
    phone: '(555) 014-7820',
  },
];

const inventorySeed = [
  {
    id: 1,
    title: 'Clean wool blankets',
    amount: 8,
    unit: 'items',
    note: 'Washed and folded, ready for pickup.',
    location: 'Riverside collection point',
    icon: '▰',
  },
  {
    id: 2,
    title: 'Kids’ winter coats',
    amount: 5,
    unit: 'items',
    note: 'Ages 5–10, gently used.',
    location: 'My location',
    icon: '♧',
  },
];

const people = [
  { x: 22, y: 59, name: 'Maya' },
  { x: 39, y: 77, name: 'Open Door' },
  { x: 82, y: 37, name: 'Harbor House' },
  { x: 84, y: 71, name: 'You' },
  { x: 61, y: 57, name: 'Northside' },
];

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

// -----------------------------------------------------------------------------
// Authentication screen
// -----------------------------------------------------------------------------

function LocationPicker({ selectedLocation, onConfirm }) {
  const mapContainerRef = useRef(null);
  const mapRef = useRef(null);

  const [query, setQuery] = useState('');
  const [suggestions, setSuggestions] = useState([]);
  const [suggestionError, setSuggestionError] = useState('');
  const [showSuggestions, setShowSuggestions] = useState(false);
  const [candidateLabel, setCandidateLabel] = useState('');
  const [mapOpen, setMapOpen] = useState(false);
  const [mapStart, setMapStart] = useState(
    selectedLocation
      ? [selectedLocation.longitude, selectedLocation.latitude]
      : [151.2093, -33.8688],
  );
  const [mapCenter, setMapCenter] = useState(selectedLocation);
  const searchBiasRef = useRef(mapStart);

  // Get Current Location
  function chooseCurrentLocation() {
    setSuggestionError('');

    if (!navigator.geolocation) {
      setSuggestionError('Location is unavailable in this browser.');
      return;
    }

    navigator.geolocation.getCurrentPosition(
      ({ coords }) => {
        const position = [coords.longitude, coords.latitude];

        setCandidateLabel('Current location');
        setMapStart(position);
        setMapCenter({
          latitude: coords.latitude,
          longitude: coords.longitude,
        });
        setShowSuggestions(false);
        setMapOpen(true);
        searchBiasRef.current = position;
      },
      () => setSuggestionError('Allow location access, or search for a place.'),
    );
  }

  // Ask Amazon Location for suggestions after the user pauses typing.
  useEffect(() => {
    const text = query.trim();

    if (text.length < 3) {
      setSuggestions([]);
      setSuggestionError('');
      return;
    }

    const controller = new AbortController();

    const timer = setTimeout(async () => {
      try {
        setSuggestionError('');

        const response = await fetch(
          `https://places.geo.${region}.amazonaws.com/v2/suggest?key=${encodeURIComponent(mapApiKey)}`,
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
        console.log('Suggest response:', response.status, responseText);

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
  }, [query]);

  // Open the mini-map around the selected suggestion.
  function chooseSuggestion(place) {
    const position = place.Place?.Position || place.Position;

    if (!position) {
      setSuggestionError('This suggestion has no map coordinates. Try another.');
      return;
    }

    setQuery(place.Title);
    setSuggestions([]);
    setMapStart(position); // AWS coordinates are [longitude, latitude]
    setMapCenter({ longitude: position[0], latitude: position[1] });
    setMapOpen(true);
    setCandidateLabel(place.Title);
    setShowSuggestions(false);
  }

  // Create and clean up the MapLibre map when the mini-map opens/closes.
  useEffect(() => {
    if (!mapOpen || !mapContainerRef.current) return;

    const map = new maplibregl.Map({
      container: mapContainerRef.current,
      style: styleUrl,
      center: mapStart,
      zoom: 15,
    });

    mapRef.current = map;
    map.addControl(new maplibregl.NavigationControl(), 'top-left');

    // The pin is fixed over the map. Moving the map changes the pin's location.
    map.on('moveend', () => {
      const center = map.getCenter();
      setMapCenter({
        latitude: center.lat,
        longitude: center.lng,
      });
    });

    return () => {
      map.remove();
      mapRef.current = null;
    };
  }, [mapOpen, mapStart]);

  function confirmLocation() {
    if (!mapRef.current) return;

    const center = mapRef.current.getCenter();

    onConfirm({
      latitude: center.lat,
      longitude: center.lng,
      label: candidateLabel || query,
    });

    setMapOpen(false);
  }

  return (
    <div className="location-search-wrap">
      <div className="location-searchbar">
        <span className="location-search-icon">⌕</span>
        <input
          value={query}
          onChange={(event) => {
            setQuery(event.target.value);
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
              Latitude: {selectedLocation.latitude.toFixed(5)} ·
              Longitude: {selectedLocation.longitude.toFixed(5)}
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

function AuthScreen({
  authMode,
  authRole,
  onAuthModeChange,
  onAuthRoleChange,
  onSubmit,
  theme,
  onToggleTheme,
  selectedLocation,
  onLocationConfirm,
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
          {/* <span className="eyebrow">A COMMUNITY THAT CARES</span> */}
          <h1>
            Warmth is
            <br />
            better <em>shared.</em>
          </h1>
          <p>
            Bringing neighbors, volunteers, and local organizations together
            to make sure everyone has what they need.
          </p>

          {/* <div className="auth-art-stats">
            <div>
              <b>One community</b>
              <small>showing up for each other</small>
            </div>
            <span>✳</span>
            <div>
              <b>Small acts</b>
              <small>that make a big difference</small>
            </div>
          </div> */}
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

          <div className="auth-welcome">
            {/* <span className="eyebrow">WELCOME TO BLANKET RUN</span> */}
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
                  <input required placeholder="e.g. Akash Majumdar" />
                </label>
                <label>
                  Phone number
                  <input required type="tel" placeholder="9876543210" />
                </label>
              </>
            )}

            <label>
              Email address
              <input required type="email" placeholder="you@example.com" />
            </label>
            <label>
              Password
              <input
                required
                type="password"
                minLength="4"
                placeholder="At least 4 characters"
              />
            </label>

            {!isLogin && (
              <LocationPicker
                selectedLocation={selectedLocation}
                onConfirm={onLocationConfirm}
              />
            )}

            <fieldset className="role-choice">
              <legend>{isLogin ? 'Continue as' : 'I’m joining as a...'}</legend>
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

            <button className="primary-button full auth-submit">
              {isLogin ? 'Sign in' : 'Create my account'}
              <Icon name="arrow" size={16} />
            </button>
          </form>

          <p className="auth-terms">
            By continuing, you agree to help make your community a little
            warmer.
          </p>
        </div>
      </main>
    </div>
  );
}

// -----------------------------------------------------------------------------
// Map and dashboard panels
// -----------------------------------------------------------------------------

function MapArea({ onOpenChat, toast }) {
  const mapContainerRef = useRef(null);
  const mapInstanceRef = useRef(null);
  const userMarkerRef = useRef(null);

  useEffect(() => {
    if (!mapContainerRef.current) return;

    if (!mapApiKey || !region) {
      console.error(
        'Missing VITE_LOCATION_API_KEY or VITE_LOCATION_REGION in .env.local',
      );
      return;
    }

    const map = new maplibregl.Map({
      container: mapContainerRef.current,
      style: styleUrl,
      center: [151.2093, -33.8688], // [longitude, latitude]
      zoom: 10,
    });

    mapInstanceRef.current = map;
    map.addControl(new maplibregl.NavigationControl(), 'top-left');

    // Temporary demo markers. Replace these with locations returned by your API.
    const samplePeople = [
      {
        name: 'Maya',
        type: 'Volunteer',
        position: [151.215, -33.862],
        preview: 'Clean wool blankets · 8; Kids’ winter coats · 5',
      },
      {
        name: 'Harbor House',
        type: 'Organizer',
        position: [151.195, -33.871],
        preview: 'Winter blankets · 24 needed',
      },
    ];

    samplePeople.forEach((person) => {
      const markerElement = document.createElement('button');
      markerElement.type = 'button';
      markerElement.className = `maplibre-marker ${person.type === 'Volunteer' ? 'volunteer-marker' : 'organizer-marker'
        }`;
      markerElement.setAttribute('aria-label', person.name);

      const popupContent = document.createElement('div');
      const title = document.createElement('strong');
      const detail = document.createElement('p');
      title.textContent = person.name;
      detail.textContent = person.preview;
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
        .setLngLat(person.position)
        .addTo(map);

      markerElement.addEventListener('mouseenter', () => {
        popup.setLngLat(person.position).addTo(map);
      });
      markerElement.addEventListener('mouseleave', () => popup.remove());
    });

    map.on('error', (event) => {
      console.error('MapLibre/Amazon Location map error:', event.error);
    });

    return () => {
      userMarkerRef.current?.remove();
      map.remove();
      mapInstanceRef.current = null;
    };
  }, []);

  const showMyLocation = () => {
    if (!navigator.geolocation) {
      toast('Location is unavailable in this browser.');
      return;
    }

    navigator.geolocation.getCurrentPosition(
      ({ coords }) => {
        const position = [coords.longitude, coords.latitude];
        mapInstanceRef.current?.flyTo({ center: position, zoom: 14 });

        if (userMarkerRef.current) {
          userMarkerRef.current.setLngLat(position);
        } else if (mapInstanceRef.current) {
          userMarkerRef.current = new maplibregl.Marker({ color: '#456d9b' })
            .setLngLat(position)
            .setPopup(new maplibregl.Popup().setText('You are here'))
            .addTo(mapInstanceRef.current);
        }
      },
      () => toast('Location permission was not granted.'),
    );
  };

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

      <button className="locate-button" type="button" onClick={showMyLocation}>
        <Icon name="pin" />
        <span>My location</span>
      </button>

      <button className="floating-chat" onClick={onOpenChat}>
        <Icon name="chat" />
        <span>Messages</span>
        <i>2</i>
      </button>
    </div>

  );
}

function RequestCard({ request, onDetails, onClaim }) {
  return (
    <article className="request-card">
      <div className="card-topline">
        <span className={`org-avatar ${request.color}`}>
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
              width: `${Math.max(
                8,
                (1 - request.amount / request.original) * 100,
              )}%`,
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

function InventoryCard({ item, onRemove, onClaim }) {
  return (
    <article className="inventory-card">
      <div className="item-illustration">{item.icon}</div>
      <div className="inventory-info">
        <h4>{item.title}</h4>
        <p>
          {item.amount} {item.unit} · {item.location}
        </p>
        <small>{item.note}</small>

        {onClaim && (
          <button
            className="text-button claim-inventory"
            type="button"
            onClick={() => onClaim(item)}
          >
            Ask to claim <Icon name="arrow" size={14} />
          </button>
        )}
      </div>

      {onRemove && (
        <button
          className="more-button"
          type="button"
          onClick={() => onRemove(item)}
          aria-label={`Remove ${item.title}`}
        >
          ···
        </button>
      )}
    </article>
  );
}

function ActivityPanel({
  isOrg,
  inventory,
  onClaimInventory,
  onCreateModal,
  onDetails,
  onRemoveInventory,
  onClaimRequest,
  onOpenProfile,
  panel,
  requests,
  role,
  setPanel,
  claimed,
  tabs,
  toast,
}) {
  return (
    <aside className="activity-panel">
      <div className="panel-head">
        <div>
          <div className="eyebrow">YOUR COMMUNITY</div>
          <h2>{isOrg ? 'Organizer Desk' : 'Volunteer Desk'}</h2>
        </div>
        <button
          className="icon-button search-button"
          type="button"
          aria-label="Search"
          onClick={() => toast('Search is coming soon.')}
        >
          <span>⌕</span>
        </button>
      </div>

      {/* <div className="welcome-strip">
        <span className="welcome-icon">✳</span>
        <span>
          <b>A little help goes a long way.</b>
          <small>Thanks for being part of this.</small>
        </span>
      </div> */}

      <div className="panel-tabs">
        {tabs.map((tab) => (
          <button
            key={tab}
            className={panel === tab ? 'active' : ''}
            type="button"
            onClick={() => setPanel(tab)}
          >
            {tab}
            {tab === 'Requests' && !isOrg && <i>{requests.length}</i>}
          </button>
        ))}
      </div>

      <div className="panel-content">
        {/* Volunteer request feed */}
        {panel === 'Requests' && !isOrg && (
          <>
            <SectionIntro
              title="Needs near you"
              subtitle="Small acts, big warmth."
              action={
                <button
                  className="text-button"
                  type="button"
                  onClick={() => toast('Showing all nearby requests.')}
                >
                  See all <Icon name="arrow" size={14} />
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

        {/* Volunteer offers */}
        {panel === 'My offers' && !isOrg && (
          <>
            <SectionIntro
              title="Your offers"
              subtitle="Every delivery makes a difference."
            />
            {claimed.length > 0 ? (
              claimed.map((request, index) => (
                <article
                  className="request-card offer-card"
                  key={`${request.id}-${index}`}
                >
                  <div className="offer-status">
                    <span className="status-dot" />
                    Awaiting organizer confirmation
                  </div>
                  <h4>{request.title}</h4>
                  <p className="request-note">
                    {request.org} · {request.amount} items offered
                  </p>
                  <div className="confirm-code">
                    <small>YOUR DELIVERY CODE</small>
                    <b>{request.code}</b>
                    <span>Share with the organizer when you deliver.</span>
                  </div>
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
          </>
        )}

        {/* Volunteer inventory */}
        {panel === 'My inventory' && !isOrg && (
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
                onRemove={onRemoveInventory}
              />
            ))}
          </>
        )}

        {/* Organizer request management */}
        {panel === 'My requests' && isOrg && (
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
                  Collecting help
                </div>
                <h4>{request.title}</h4>
                <p className="request-note">
                  {request.amount} of {request.original} still needed ·{' '}
                  {request.distance}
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

        {/* Organizer view of volunteer inventory */}
        {panel === 'Nearby inventory' && isOrg && (
          <>
            <SectionIntro
              title="Available nearby"
              subtitle="Community items ready to share."
            />
            {inventory.map((item) => (
              <InventoryCard
                key={item.id}
                item={item}
                onClaim={onClaimInventory}
              />
            ))}
          </>
        )}

        {/* Placeholder for future delivery tracking */}
        {panel === 'Ongoing' && isOrg && (
          <div className="empty-state">
            <span>✳</span>
            <h3>Deliveries in motion</h3>
            <p>
              Once volunteers accept your request, their delivery updates will
              show here.
            </p>
            <button
              className="text-button"
              type="button"
              onClick={() => setPanel('My requests')}
            >
              Back to requests <Icon name="arrow" size={14} />
            </button>
          </div>
        )}
      </div>

      {/* <div className="panel-bottom">
        <button
          className="profile-row"
          type="button"
          onClick={onOpenProfile}
        >
          <span className="avatar-small">AM</span>
          <span>
            <b>Alex Morgan</b>
            <small>{role} · Portland, OR</small>
          </span>
          <span className="profile-chevron">↗</span>
        </button>
      </div> */}
    </aside>
  );
}

// -----------------------------------------------------------------------------
// Drawers and modal dialogs
// -----------------------------------------------------------------------------

function ProfileDrawer({ onClose, onSignOut, onToast, role }) {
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
          <span className="avatar-large">AM</span>
          <h3>Alex Morgan</h3>
          <p>{role} · Portland, Oregon</p>
          <button
            className="outline-button"
            type="button"
            onClick={() => onToast('Profile editing will be available soon.')}
          >
            Edit profile
          </button>
        </div>

        <div className="profile-fields">
          <div>
            <small>EMAIL ADDRESS</small>
            <b>alex.morgan@email.com</b>
          </div>
          <div>
            <small>PHONE NUMBER</small>
            <b>(555) 010-2486</b>
          </div>
          <div>
            <small>YOUR LOCATION</small>
            <b>
              <Icon name="pin" size={14} /> Portland, Oregon
            </b>
          </div>
          <div>
            <small>ACCOUNT TYPE</small>
            <b>{role}</b>
          </div>
        </div>

        <button className="signout-button" type="button" onClick={onSignOut}>
          Sign out
        </button>
      </aside>
    </>
  );
}

function ChatDrawer({ chatText, messages, onChange, onClose, onSend }) {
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
              Messages <span className="inbox-count">2</span>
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
          <button className="chat-person active-chat" type="button">
            <span className="org-avatar rose">HH</span>
            <span>
              <b>Harbor House</b>
              <small>Thanks for reaching out...</small>
            </span>
            <time>10:42</time>
          </button>
          <button className="chat-person" type="button">
            <span className="org-avatar sage">NC</span>
            <span>
              <b>Northside Community</b>
              <small>Pickup is at the side entrance.</small>
            </span>
            <time>Yesterday</time>
          </button>
        </div>

        <div className="chat-thread-head">
          <span className="org-avatar rose">HH</span>
          <span>
            <b>Harbor House</b>
            <small>
              <i className="status-dot" /> Usually replies quickly
            </small>
          </span>
        </div>

        <div className="chat-thread">
          <div className="date-separator">TODAY</div>
          <div className="message received">
            Hi there! Thanks for helping our neighbors. Let me know if you have
            any questions.
            <small>10:42 AM</small>
          </div>
          {messages.slice(1).map((message, index) => (
            <div className="message sent" key={index}>
              {message}
              <small>Just now</small>
            </div>
          ))}
        </div>

        <form className="chat-compose" onSubmit={onSend}>
          <input
            value={chatText}
            onChange={onChange}
            placeholder="Write a message..."
          />
          <button
            className="send-button"
            type="submit"
            aria-label="Send message"
          >
            ↗
          </button>
        </form>
      </section>
    </>
  );
}

function CommunityModal({
  activeRequest,
  amount,
  modal,
  newAmount,
  newTitle,
  onAddInventory,
  onAddRequest,
  onAmountChange,
  onClaim,
  onClose,
  onNewAmountChange,
  onNewTitleChange,
  onOpenClaim,
}) {
  const modalEyebrow =
    modal === 'claim'
      ? 'LEND A HAND'
      : modal === 'details'
        ? 'REQUEST DETAILS'
        : 'COMMUNITY BOARD';
  const modalTitle =
    modal === 'claim'
      ? 'Offer to help'
      : modal === 'details'
        ? activeRequest?.title
        : modal === 'newRequest'
          ? 'Post a request'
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

            <div className="amount-picker">
              <div>
                <b>How many can you offer?</b>
                <small>{activeRequest.amount} still needed</small>
              </div>
              <div className="stepper">
                <button
                  type="button"
                  onClick={() => onAmountChange(Math.max(1, Number(amount) - 1))}
                >
                  −
                </button>
                <input
                  type="number"
                  min="1"
                  max={activeRequest.amount}
                  value={amount}
                  onChange={(event) =>
                    onAmountChange(
                      Math.min(
                        activeRequest.amount,
                        Math.max(1, Number(event.target.value)),
                      ),
                    )
                  }
                />
                <button
                  type="button"
                  onClick={() =>
                    onAmountChange(
                      Math.min(activeRequest.amount, Number(amount) + 1),
                    )
                  }
                >
                  +
                </button>
              </div>
            </div>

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
              onClick={onClaim}
            >
              Send my offer <Icon name="arrow" size={16} />
            </button>
          </>
        )}

        {modal === 'details' && activeRequest && (
          <>
            <div className="detail-org">
              <span className={`org-avatar ${activeRequest.color}`}>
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

            <button
              className="primary-button full"
              type="button"
              onClick={() => onOpenClaim(activeRequest)}
            >
              I can help <Icon name="arrow" size={16} />
            </button>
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
                value={newTitle}
                onChange={onNewTitleChange}
                placeholder="e.g. Winter blankets"
              />
            </label>
            <label>
              Quantity
              <input
                required
                type="number"
                min="1"
                value={newAmount}
                onChange={onNewAmountChange}
                placeholder="How many?"
              />
            </label>
            <label>
              Note (optional)
              <textarea
                placeholder="Add a little more detail..."
                rows="3"
              />
            </label>

            <div className="upload-placeholder">
              ＋
              <span>
                Add photos
                <small>Optional · up to 3 images</small>
              </span>
            </div>

            <div className="privacy-note">
              <span>
                <Icon name="pin" size={16} />
              </span>
              <p>
                Your location and contact details will be visible to the
                community.
              </p>
            </div>

            <button className="primary-button full">
              {modal === 'newRequest' ? 'Post request' : 'Add to inventory'}
              <Icon name="arrow" size={16} />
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

export default function App() {
  // Authentication and theme state.
  const [signedIn, setSignedIn] = useState(false);
  const [selectedLocation, setSelectedLocation] = useState(null);
  const [theme, setTheme] = useState(
    () => localStorage.getItem('blanket-run-theme') || 'day',
  );
  const [authMode, setAuthMode] = useState('login');
  const [authRole, setAuthRole] = useState('Volunteer');
  const [role, setRole] = useState('Volunteer');

  // Community data and dashboard state.
  const [requests, setRequests] = useState(initialRequests);
  const [inventory, setInventory] = useState(inventorySeed);
  const [claimed, setClaimed] = useState([]);
  const [panel, setPanel] = useState('Requests');

  // Drawers, modal state, and transient form values.
  const [profileOpen, setProfileOpen] = useState(false);
  const [chatOpen, setChatOpen] = useState(false);
  const [modal, setModal] = useState('');
  const [activeRequest, setActiveRequest] = useState(null);
  const [amount, setAmount] = useState(1);
  const [notice, setNotice] = useState('');
  const [newTitle, setNewTitle] = useState('');
  const [newAmount, setNewAmount] = useState('');
  const [chatText, setChatText] = useState('');
  const [messages, setMessages] = useState([
    'Hi there! Thanks for helping our neighbors. Let me know if you have any questions.',
  ]);

  useEffect(() => {
    localStorage.setItem('blanket-run-theme', theme);
  }, [theme]);

  // Shared feedback helper used by map actions and dashboard actions.
  const toast = (message) => {
    setNotice(message);
    window.setTimeout(() => setNotice(''), 2600);
  };

  const toggleTheme = () => {
    setTheme((currentTheme) => (currentTheme === 'day' ? 'night' : 'day'));
  };

  const handleSignIn = (event) => {
    event.preventDefault();
    if (authMode === 'register' && !selectedLocation) {
      toast('Choose and confirm your location first.');
      return;
    }
    setRole(authRole);
    setSignedIn(true);
    setPanel(authRole === 'Organizer' ? 'My requests' : 'Requests');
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
    setNewTitle('');
    setNewAmount('');
    setModal(modalName);
  };

  // Move the offered quantity from a request into the volunteer's offers.
  const claimRequest = () => {
    if (!activeRequest || amount < 1 || amount > activeRequest.amount) return;

    const offeredAmount = Number(amount);

    setRequests((oldRequests) =>
      oldRequests
        .map((request) =>
          request.id === activeRequest.id
            ? { ...request, amount: request.amount - offeredAmount }
            : request,
        )
        .filter((request) => request.amount > 0),
    );
    setClaimed((oldClaimed) => [
      ...oldClaimed,
      {
        ...activeRequest,
        amount: offeredAmount,
        code: String(Math.floor(100000 + Math.random() * 900000)),
      },
    ]);
    setModal('');
    toast(`Your offer is on its way to ${activeRequest.org}.`);
  };

  const addRequest = (event) => {
    event.preventDefault();
    if (!newTitle.trim() || !newAmount) return;

    setRequests((oldRequests) => [
      {
        id: Date.now(),
        title: newTitle,
        org: 'Your organization',
        amount: Number(newAmount),
        original: Number(newAmount),
        distance: 'Nearby',
        address: 'Set collection location',
        note: 'A new community request.',
        initials: 'YO',
        color: 'sage',
        phone: '(555) 010-0000',
      },
      ...oldRequests,
    ]);
    setNewTitle('');
    setNewAmount('');
    setModal('');
    toast('Request posted for nearby volunteers.');
  };

  const addInventory = (event) => {
    event.preventDefault();
    if (!newTitle.trim() || !newAmount) return;

    setInventory((oldInventory) => [
      ...oldInventory,
      {
        id: Date.now(),
        title: newTitle,
        amount: Number(newAmount),
        unit: 'items',
        note: 'Available to share with the community.',
        location: 'My location',
        icon: '▰',
      },
    ]);
    setNewTitle('');
    setNewAmount('');
    setModal('');
    toast('Item added to your inventory.');
  };

  const removeInventory = (item) => {
    setInventory((oldInventory) =>
      oldInventory.filter((inventoryItem) => inventoryItem.id !== item.id),
    );
    toast('Item removed from inventory.');
  };

  const claimInventory = () => {
    toast('Claim request sent to the volunteer.');
  };

  const sendMessage = (event) => {
    event.preventDefault();
    if (!chatText.trim()) return;

    setMessages((oldMessages) => [...oldMessages, chatText]);
    setChatText('');
  };

  const signOut = () => {
    setProfileOpen(false);
    setSignedIn(false);
    setAuthMode('login');
  };

  const isOrg = role === 'Organizer';
  const tabs = isOrg
    ? ['My requests', 'Nearby inventory', 'Ongoing']
    : ['Requests', 'My offers', 'My inventory'];

  if (!signedIn) {
    return (
      <AuthScreen
        authMode={authMode}
        authRole={authRole}
        onAuthModeChange={setAuthMode}
        onAuthRoleChange={setAuthRole}
        onSubmit={handleSignIn}
        theme={theme}
        onToggleTheme={toggleTheme}
        selectedLocation={selectedLocation}
        onLocationConfirm={setSelectedLocation}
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
          <span>Portland, OR</span>
        </div>

        <div className="top-actions">
          <span className="account-role">
            <i className="role-indicator" /> {role}
          </span>
          <ThemeToggle theme={theme} onToggle={toggleTheme} />
          <button
            className="avatar-button"
            type="button"
            onClick={() => setProfileOpen(true)}
            aria-label="Open profile"
          >
            AM
          </button>
        </div>
      </header>

      {/* Main workspace: illustrated map plus the role-specific activity panel. */}
      <main className="workspace">
        <MapArea
          isOrg={isOrg}
          onOpenChat={() => setChatOpen(true)}
          toast={toast}
        />
        <ActivityPanel
          isOrg={isOrg}
          inventory={inventory}
          onClaimInventory={claimInventory}
          onCreateModal={openCreateModal}
          onDetails={openDetails}
          onRemoveInventory={removeInventory}
          onClaimRequest={openClaim}
          onOpenProfile={() => setProfileOpen(true)}
          panel={panel}
          requests={requests}
          role={role}
          setPanel={setPanel}
          claimed={claimed}
          tabs={tabs}
          toast={toast}
        />
      </main>

      {/* Drawers and modal dialogs sit above the main workspace. */}
      {profileOpen && (
        <ProfileDrawer
          onClose={() => setProfileOpen(false)}
          onSignOut={signOut}
          onToast={toast}
          role={role}
        />
      )}

      {chatOpen && (
        <ChatDrawer
          chatText={chatText}
          messages={messages}
          onChange={(event) => setChatText(event.target.value)}
          onClose={() => setChatOpen(false)}
          onSend={sendMessage}
        />
      )}

      {modal && (
        <CommunityModal
          activeRequest={activeRequest}
          amount={amount}
          modal={modal}
          newAmount={newAmount}
          newTitle={newTitle}
          onAddInventory={addInventory}
          onAddRequest={addRequest}
          onAmountChange={setAmount}
          onClaim={claimRequest}
          onClose={() => setModal('')}
          onNewAmountChange={(event) => setNewAmount(event.target.value)}
          onNewTitleChange={(event) => setNewTitle(event.target.value)}
          onOpenClaim={openClaim}
        />
      )}

      {notice && <div className="toast">✳ &nbsp;{notice}</div>}
    </div>
  );
}
