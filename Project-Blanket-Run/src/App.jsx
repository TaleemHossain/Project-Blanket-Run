import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import * as maplibregl from 'maplibre-gl';
import 'maplibre-gl/dist/maplibre-gl.css';
import workerUrl from 'maplibre-gl/dist/maplibre-gl-worker.mjs?worker&url';
import { api, loadAuth, saveAuth, uploadImage } from './api';
import { createStompClient } from './ws';
import './style.css';

maplibregl.setWorkerUrl(workerUrl);

const mapApiKey = import.meta.env.VITE_LOCATION_API_KEY;
const mapRegion = import.meta.env.VITE_LOCATION_REGION || 'ap-southeast-2';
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
    ? `https://maps.geo.${mapRegion}.amazonaws.com/v2/styles/Hybrid/descriptor?key=${mapApiKey}`
    : FALLBACK_MAP_STYLE;

async function reverseGeocode(lat, lng) {
  if (!mapApiKey) return null;
  try {
    const res = await fetch(
      `https://places.geo.${mapRegion}.amazonaws.com/v2/reverse-geocode?key=${encodeURIComponent(mapApiKey)}`,
      {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ QueryPosition: [lng, lat], MaxResults: 1 }),
      },
    );
    if (!res.ok) return null;
    const data = await res.json();
    const item = data.ResultItems?.[0];
    if (!item) return null;
    const addr = item.Address || {};
    const parts = [addr.District || addr.Locality, addr.Region?.Name || addr.Country?.Name].filter(Boolean);
    return parts.length > 0 ? parts.join(', ') : (addr.Label || item.Title || null);
  } catch {
    return null;
  }
}

function Icon({ name, size = 18 }) {
  const paths = {
    pin: <><path d="M20 10c0 5-8 12-8 12S4 15 4 10a8 8 0 1 1 16 0Z"/><circle cx="12" cy="10" r="2.5"/></>,
    box: <><path d="m4 7 8-4 8 4v10l-8 4-8-4z"/><path d="m4 7 8 4 8-4M12 11v10"/></>,
    chat: <><path d="M21 11.5a8.5 8.5 0 0 1-9 8.5 9 9 0 0 1-4-.9L3 21l1.8-4.1A8.2 8.2 0 0 1 3 11.5 8.5 8.5 0 0 1 12 3a8.5 8.5 0 0 1 9 8.5Z"/><path d="M8 12h.01M12 12h.01M16 12h.01"/></>,
    user: <><circle cx="12" cy="8" r="4"/><path d="M4 21a8 8 0 0 1 16 0"/></>,
    close: <path d="m18 6-12 12M6 6l12 12"/>,
    plus: <path d="M12 5v14M5 12h14"/>,
    arrow: <><path d="M5 12h14"/><path d="m13 6 6 6-6 6"/></>,
    clock: <><circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/></>,
    heart: <path d="M20.8 8.7c0 5.1-8.8 10-8.8 10S3.2 13.8 3.2 8.7A4.7 4.7 0 0 1 12 6a4.7 4.7 0 0 1 8.8 2.7Z"/>,
  };
  return <svg width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">{paths[name]}</svg>;
}

function AuthImage({ objectKey, alt }) {
  const [src, setSrc] = useState(null);
  useEffect(() => {
    if (!objectKey) return undefined;
    let active = true;
    let revokeUrl = null;
    api.fetchImageObjectUrl(objectKey)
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
  return <img src={src} alt={alt || 'Uploaded photo'} style={{ width: '72px', height: '72px', objectFit: 'cover', borderRadius: '10px', border: '1px solid rgba(0,0,0,0.08)' }} />;
}

function LocationPicker({ value, selectedLocation, onTextChange, onConfirm }) {
  const mapContainerRef = useRef(null);
  const mapRef = useRef(null);

  const [suggestions, setSuggestions] = useState([]);
  const [suggestionError, setSuggestionError] = useState('');
  const [showSuggestions, setShowSuggestions] = useState(false);
  const [locating, setLocating] = useState(false);
  const [candidateLabel, setCandidateLabel] = useState('');
  const [mapOpen, setMapOpen] = useState(false);
  const [mapStart, setMapStart] = useState(
    selectedLocation
      ? [selectedLocation.longitude, selectedLocation.latitude]
      : [151.2093, -33.8688],
  );
  const [mapCenter, setMapCenter] = useState(selectedLocation);
  const searchBiasRef = useRef(mapStart);

  function chooseCurrentLocation() {
    setSuggestionError('');
    if (!navigator.geolocation) {
      setSuggestionError('Location is unavailable in this browser.');
      return;
    }
    setLocating(true);
    navigator.geolocation.getCurrentPosition(
      async ({ coords }) => {
        const position = [coords.longitude, coords.latitude];
        searchBiasRef.current = position;
        setMapStart(position);
        setMapCenter({ latitude: coords.latitude, longitude: coords.longitude });
        const resolved = await reverseGeocode(coords.latitude, coords.longitude);
        const label = resolved || (value?.trim() && value.trim() !== 'Current location' ? value.trim() : null) || 'Current location';
        setCandidateLabel(label);
        onTextChange(label);
        onConfirm({ latitude: coords.latitude, longitude: coords.longitude, label });
        setLocating(false);
        setShowSuggestions(false);
        setMapOpen(true);
      },
      (err) => {
        setLocating(false);
        if (err?.code === 1) {
          setSuggestionError('Location permission denied. Allow browser location access, or search/type your city.');
        } else if (err?.code === 3) {
          setSuggestionError('Location request timed out. Try again or search for your city.');
        } else {
          setSuggestionError('Unable to detect current location. Search or type your city.');
        }
      },
      { enableHighAccuracy: true, timeout: 10000, maximumAge: 30000 },
    );
  }

  useEffect(() => {
    const text = (value || '').trim();
    if (!mapApiKey || text.length < 3) {
      return;
    }

    const controller = new AbortController();
    const timer = setTimeout(async () => {
      try {
        setSuggestionError('');
        const response = await fetch(
          `https://places.geo.${mapRegion}.amazonaws.com/v2/suggest?key=${encodeURIComponent(mapApiKey)}`,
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
          throw new Error(data.Message || data.message || `Search failed (${response.status})`);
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

  function chooseSuggestion(place) {
    const position = place.Place?.Position || place.Position;
    if (!position) {
      setSuggestionError('This suggestion has no map coordinates. Try another.');
      return;
    }
    onTextChange(place.Title);
    setSuggestions([]);
    setMapStart(position);
    setMapCenter({ longitude: position[0], latitude: position[1] });
    setMapOpen(true);
    setCandidateLabel(place.Title);
    setShowSuggestions(false);
  }

  useEffect(() => {
    if (!mapOpen || !mapContainerRef.current) return;
    const map = new maplibregl.Map({
      container: mapContainerRef.current,
      style: getMapStyle(),
      center: mapStart,
      zoom: 15,
    });
    mapRef.current = map;
    map.addControl(new maplibregl.NavigationControl(), 'top-left');
    map.on('moveend', () => {
      const center = map.getCenter();
      setMapCenter({ latitude: center.lat, longitude: center.lng });
    });
    return () => {
      map.remove();
      mapRef.current = null;
    };
  }, [mapOpen, mapStart]);

  async function confirmLocation() {
    if (!mapRef.current) return;
    const center = mapRef.current.getCenter();
    const moved = Math.abs(center.lat - mapStart[1]) > 0.001 || Math.abs(center.lng - mapStart[0]) > 0.001;
    let label = candidateLabel || value?.trim() || 'Selected location';
    if (moved || label === 'Current location') {
      const resolved = await reverseGeocode(center.lat, center.lng);
      if (resolved) label = resolved;
    }
    setCandidateLabel(label);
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
            const nextVal = event.target.value;
            onTextChange(nextVal);
            setShowSuggestions(true);
            if (!mapApiKey || nextVal.trim().length < 3) {
              setSuggestions([]);
              setSuggestionError('');
            }
          }}
          onFocus={() => setShowSuggestions(true)}
          onBlur={() => setShowSuggestions(false)}
          placeholder="Search for a place or city"
          aria-label="Search for a location"
        />
      </div>

      {showSuggestions && (
        <div className="location-suggestions" onMouseDown={(event) => event.preventDefault()}>
          <button
            className="location-suggestion current-location-suggestion"
            type="button"
            disabled={locating}
            onClick={chooseCurrentLocation}
          >
            <span className="location-suggestion-icon">⌖</span>
            <span>
              <b>{locating ? 'Detecting your location...' : 'Use my current location'}</b>
              <small>{locating ? 'Waiting for browser location' : 'Pinpoint on the map'}</small>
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
              Latitude: {selectedLocation.latitude.toFixed(5)} · Longitude: {selectedLocation.longitude.toFixed(5)}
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
          <section className="location-map-popup" role="dialog" aria-modal="true" aria-label="Confirm your location">
            <div className="location-map-square">
              <div ref={mapContainerRef} className="location-map-canvas" />
              <div className="location-center-pin" aria-hidden="true">📍</div>
              <div className="location-map-footer">
                <span>
                  {mapCenter
                    ? `${mapCenter.latitude.toFixed(5)}, ${mapCenter.longitude.toFixed(5)}`
                    : 'Move the map to adjust the pin'}
                </span>
                <button type="button" onClick={confirmLocation}>Confirm location</button>
              </div>
            </div>
          </section>
        </div>
      )}
    </div>
  );
}

function MapArea({ user, mapPins, totalUnread, onOpenChat, onLocateMe, onSelectPin, toast }) {
  const mapContainerRef = useRef(null);
  const mapInstanceRef = useRef(null);
  const markersRef = useRef([]);

  const centerLng = user?.longitude ?? 151.2093;
  const centerLat = user?.latitude ?? -33.8688;

  useEffect(() => {
    if (!mapContainerRef.current) return;
    const map = new maplibregl.Map({
      container: mapContainerRef.current,
      style: getMapStyle(),
      center: [centerLng, centerLat],
      zoom: 12,
    });
    mapInstanceRef.current = map;
    map.addControl(new maplibregl.NavigationControl(), 'top-left');
    map.on('error', (event) => {
      console.error('MapLibre map error:', event.error);
    });
    return () => {
      markersRef.current.forEach((m) => m.remove());
      markersRef.current = [];
      map.remove();
      mapInstanceRef.current = null;
    };
  }, [centerLng, centerLat]);

  useEffect(() => {
    const map = mapInstanceRef.current;
    if (!map) return;

    markersRef.current.forEach((m) => m.remove());
    markersRef.current = [];

    mapPins.forEach((p) => {
      if (p.latitude == null || p.longitude == null) return;
      const position = [p.longitude, p.latitude];

      if (p.isYou) {
        const youMarker = new maplibregl.Marker({ color: '#456d9b' })
          .setLngLat(position)
          .setPopup(new maplibregl.Popup().setText('You are here'))
          .addTo(map);
        markersRef.current.push(youMarker);
        return;
      }

      const markerElement = document.createElement('button');
      markerElement.type = 'button';
      markerElement.className = `maplibre-marker ${p.role === 'ORGANIZER' ? 'organizer-marker' : 'volunteer-marker'}`;
      markerElement.setAttribute('aria-label', p.name);

      const popupContent = document.createElement('div');
      const title = document.createElement('strong');
      const detail = document.createElement('p');
      title.textContent = p.name;
      detail.textContent = `${p.role === 'ORGANIZER' ? 'Organizer' : 'Volunteer'}${p.distance ? ` · ${p.distance}` : ''}`;
      popupContent.append(title, detail);

      const popup = new maplibregl.Popup({
        closeButton: false,
        closeOnClick: false,
        offset: 18,
      }).setDOMContent(popupContent);

      const marker = new maplibregl.Marker({ element: markerElement, anchor: 'bottom' })
        .setLngLat(position)
        .addTo(map);

      markerElement.addEventListener('mouseenter', () => {
        popup.setLngLat(position).addTo(map);
      });
      markerElement.addEventListener('mouseleave', () => popup.remove());
      markerElement.addEventListener('click', () => {
        if (onSelectPin) {
          onSelectPin(p);
        } else {
          toast(`${p.name} (${p.distance || 'nearby'})`);
        }
      });

      markersRef.current.push(marker);
    });
  }, [mapPins, onSelectPin, toast]);

  return (
    <div className="map-area">
      <div ref={mapContainerRef} className="map-canvas maplibre-canvas" aria-label="Community map" />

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

export default function App() {
  const [auth, setAuth] = useState(() => loadAuth());
  const [theme, setTheme] = useState(() => localStorage.getItem('blanket-run-theme') || 'day');
  useEffect(() => { localStorage.setItem('blanket-run-theme', theme); }, [theme]);

  // Auth form state
  const [authMode, setAuthMode] = useState('login');
  const [authRole, setAuthRole] = useState('Volunteer');
  const [authName, setAuthName] = useState('');
  const [authPhone, setAuthPhone] = useState('');
  const [authEmail, setAuthEmail] = useState('');
  const [authPassword, setAuthPassword] = useState('');
  const [authLocation, setAuthLocation] = useState('');
  const [selectedLocation, setSelectedLocation] = useState(null);
  const [authBusy, setAuthBusy] = useState(false);
  const [pendingVerification, setPendingVerification] = useState(null);
  const [verificationCode, setVerificationCode] = useState('');

  // Domain state
  const [requests, setRequests] = useState([]);
  const [inventory, setInventory] = useState([]);
  const [deliveries, setDeliveries] = useState([]);
  const [claims, setClaims] = useState([]);
  const [mapData, setMapData] = useState(null);

  // UI state
  const [panel, setPanel] = useState(() => (loadAuth()?.user?.role === 'ORGANIZER' ? 'My requests' : 'Requests'));
  const [profileOpen, setProfileOpen] = useState(false);
  const [chatOpen, setChatOpen] = useState(false);
  const [modal, setModal] = useState('');
  const [activeRequest, setActiveRequest] = useState(null);
  const [activeInventory, setActiveInventory] = useState(null);
  const [amount, setAmount] = useState(1);
  const [notice, setNotice] = useState('');
  const [busy, setBusy] = useState(false);

  // Create / Edit form state
  const [newTitle, setNewTitle] = useState('');
  const [newAmount, setNewAmount] = useState('');
  const [newNote, setNewNote] = useState('');
  const [selectedFiles, setSelectedFiles] = useState([]);
  const [editName, setEditName] = useState('');
  const [editPhone, setEditPhone] = useState('');
  const [editLocation, setEditLocation] = useState('');

  // Chat state
  const [conversations, setConversations] = useState([]);
  const [chatContacts, setChatContacts] = useState([]);
  const [activeConvId, setActiveConvId] = useState(null);
  const [chatMessages, setChatMessages] = useState([]);
  const [chatText, setChatText] = useState('');
  const stompRef = useRef(null);
  const activeConvRef = useRef(null);
  useEffect(() => { activeConvRef.current = activeConvId; }, [activeConvId]);

  const toast = useCallback((message) => {
    setNotice(message);
    window.setTimeout(() => setNotice(''), 3200);
  }, []);

  const user = auth?.user || null;
  const isOrg = user?.role === 'ORGANIZER';
  const roleLabel = isOrg ? 'Organizer' : 'Volunteer';

  const loadDashboard = useCallback(async (currentUser) => {
    if (!currentUser) return;
    const orgMode = currentUser.role === 'ORGANIZER';
    try {
      const [inboxList, contactsList, nearbyMap] = await Promise.all([
        api.getInbox().catch(() => []),
        api.getChatContacts().catch(() => []),
        api.getNearbyMap(currentUser.latitude, currentUser.longitude).catch(() => null),
      ]);
      setConversations(inboxList);
      setChatContacts(contactsList);
      setMapData(nearbyMap);
      if (!activeConvRef.current && inboxList.length > 0) {
        setActiveConvId(inboxList[0].conversationId);
      }

      if (orgMode) {
        const [myReqs, nearbyInv, ongoingDel, myClaims] = await Promise.all([
          api.getMyRequests().catch(() => []),
          api.getNearbyInventory().catch(() => []),
          api.getOngoingDeliveries().catch(() => []),
          api.getMyClaims().catch(() => []),
        ]);
        setRequests(myReqs);
        setInventory(nearbyInv);
        setDeliveries(ongoingDel);
        setClaims(myClaims);
      } else {
        const [pendingReqs, myOffers, myInv, incomingClaims] = await Promise.all([
          api.getPendingRequests().catch(() => []),
          api.getMyDeliveries().catch(() => []),
          api.getMyInventory().catch(() => []),
          api.getIncomingClaims().catch(() => []),
        ]);
        setRequests(pendingReqs);
        setDeliveries(myOffers);
        setInventory(myInv);
        setClaims(incomingClaims);
      }
    } catch (err) {
      toast(err.message || 'Could not load community data.');
    }
  }, [toast]);

  // Verify stored token on initial mount
  useEffect(() => {
    const stored = loadAuth();
    if (!stored?.accessToken) return;
    api.getMe()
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

  // WebSocket STOMP connection
  useEffect(() => {
    if (!auth?.accessToken || !user) return;
    const client = createStompClient(auth.accessToken, {
      onMessage: (msg) => {
        if (msg.conversationId === activeConvRef.current) {
          setChatMessages((old) => (old.some((m) => m.messageId === msg.messageId) ? old : [...old, msg]));
        }
        api.getInbox().then(setConversations).catch(() => {});
      },
      onNotification: (notif) => {
        toast(notif.message || notif.title);
        loadDashboard(user);
      },
      onNewRequest: (req) => {
        if (user.role === 'VOLUNTEER') {
          setRequests((old) => (old.some((r) => r.id === req.id) ? old : [req, ...old]));
          toast(`New request: ${req.title}`);
        }
      },
    });
    stompRef.current = client;
    return () => {
      client.deactivate();
      stompRef.current = null;
    };
  }, [auth?.accessToken, user, loadDashboard, toast]);

  // Load messages when active conversation changes or chat opens
  useEffect(() => {
    if (!chatOpen || !activeConvId || !auth?.accessToken) return;
    api.getMessages(activeConvId)
      .then((msgs) => {
        setChatMessages(msgs);
        api.markConversationRead(activeConvId)
          .then(() => api.getInbox().then(setConversations))
          .catch(() => {});
      })
      .catch((err) => toast(err.message));
  }, [chatOpen, activeConvId, auth?.accessToken, toast]);

  const handleAuthSubmit = async (e) => {
    e.preventDefault();
    setAuthBusy(true);
    try {
      const payload = {
        name: authName,
        phone: authPhone,
        email: authEmail,
        password: authPassword,
        location: authLocation || selectedLocation?.label || 'Sydney',
        latitude: selectedLocation?.latitude,
        longitude: selectedLocation?.longitude,
        role: authRole,
      };
      const data = authMode === 'login'
        ? await api.login({ email: authEmail, password: authPassword })
        : await api.register(payload);

      if (authMode === 'register' && data?.verificationRequired) {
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
        setAuthPassword('');
        toast('We sent a verification code to your email.');
        return;
      }

      saveAuth(data);
      setAuth(data);
      setPanel(data.user.role === 'ORGANIZER' ? 'My requests' : 'Requests');
      setAuthPassword('');
      await loadDashboard(data.user);
    } catch (err) {
      toast(err.message || 'Authentication failed.');
    } finally {
      setAuthBusy(false);
    }
  };

  const handleVerifyEmail = async (e) => {
    e.preventDefault();
    if (!pendingVerification) return;
    setAuthBusy(true);
    try {
      await api.verifyEmail({
        ...pendingVerification,
        code: verificationCode.trim(),
      });
      setAuthEmail(pendingVerification.email);
      setPendingVerification(null);
      setVerificationCode('');
      setAuthPassword('');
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
      // Clear local session regardless
    }
    if (stompRef.current) {
      stompRef.current.deactivate();
      stompRef.current = null;
    }
    saveAuth(null);
    setAuth(null);
    setProfileOpen(false);
    setChatOpen(false);
    setAuthMode('login');
  };

  const openClaim = (request) => { setActiveRequest(request); setAmount(1); setModal('claim'); };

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

  const handleApproveOffer = async (deliveryId) => {
    try {
      await api.approveDelivery(deliveryId);
      toast('Offer accepted! Resources updated.');
      await loadDashboard(user);
    } catch (err) {
      toast(err.message);
    }
  };

  const handleRejectOffer = async (deliveryId) => {
    try {
      await api.rejectDelivery(deliveryId);
      toast('Offer declined.');
      await loadDashboard(user);
    } catch (err) {
      toast(err.message);
    }
  };

  const handleWithdrawDelivery = async (deliveryId) => {
    try {
      await api.withdrawDelivery(deliveryId);
      toast('Offer withdrawn and quantity restored.');
      await loadDashboard(user);
    } catch (err) {
      toast(err.message);
    }
  };

  const handleMarkDelivered = async (deliveryId) => {
    try {
      await api.deliverDelivery(deliveryId);
      toast('Marked as delivered!');
      await loadDashboard(user);
    } catch (err) {
      toast(err.message);
    }
  };

  const handleFilePick = (e) => {
    const files = Array.from(e.target.files || []).slice(0, 3);
    setSelectedFiles(files);
  };

  const addRequest = async (e) => {
    e.preventDefault();
    if (!newTitle.trim() || !newAmount) return;
    setBusy(true);
    try {
      const imageUrls = [];
      for (const file of selectedFiles) {
        imageUrls.push(await uploadImage(file, 'requests'));
      }
      const res = await api.createRequest({
        title: newTitle.trim(),
        original: Number(newAmount),
        note: newNote.trim() || undefined,
        imageUrls,
      });
      setNewTitle(''); setNewAmount(''); setNewNote(''); setSelectedFiles([]);
      setModal('');
      toast(`Request posted! Private PIN: ${res.privateReferenceCode}`);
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

  const addInventory = async (e) => {
    e.preventDefault();
    if (!newTitle.trim() || !newAmount) return;
    setBusy(true);
    try {
      const imageUrls = [];
      for (const file of selectedFiles) {
        imageUrls.push(await uploadImage(file, 'inventory'));
      }
      await api.addInventory({
        title: newTitle.trim(),
        amount: Number(newAmount),
        note: newNote.trim() || undefined,
        imageUrls,
      });
      setNewTitle(''); setNewAmount(''); setNewNote(''); setSelectedFiles([]);
      setModal('');
      toast('Item added to your inventory.');
      await loadDashboard(user);
    } catch (err) {
      toast(err.message);
    } finally {
      setBusy(false);
    }
  };

  const handleDeleteInventory = async (inventoryId) => {
    try {
      await api.deleteInventory(inventoryId);
      toast('Item removed from inventory.');
      await loadDashboard(user);
    } catch (err) {
      toast(err.message);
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

  const handleApproveClaim = async (claimId) => {
    try {
      await api.approveClaim(claimId);
      toast('Claim approved! Ready for delivery.');
      await loadDashboard(user);
    } catch (err) {
      toast(err.message);
    }
  };

  const handleRejectClaim = async (claimId) => {
    try {
      await api.rejectClaim(claimId);
      toast('Claim declined.');
      await loadDashboard(user);
    } catch (err) {
      toast(err.message);
    }
  };

  const handleMarkClaimDelivered = async (claimId) => {
    try {
      await api.deliverClaim(claimId);
      toast('Claim marked as delivered!');
      await loadDashboard(user);
    } catch (err) {
      toast(err.message);
    }
  };

  const openEditProfile = () => {
    setEditName(user.name || '');
    setEditPhone(user.phone || '');
    setEditLocation(user.location || '');
    setProfileOpen(false);
    setModal('editProfile');
  };

  const saveProfile = async (e) => {
    e.preventDefault();
    setBusy(true);
    try {
      const updatedUser = await api.updateMe({
        name: editName.trim(),
        phone: editPhone.trim(),
        location: editLocation.trim(),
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
    const updateWithCoords = async (lat, lng) => {
      try {
        const resolved = await reverseGeocode(lat, lng);
        const updatedUser = await api.updateLocation({
          latitude: lat,
          longitude: lng,
          ...(resolved ? { location: resolved } : {}),
        });
        const updatedAuth = { ...auth, user: updatedUser };
        saveAuth(updatedAuth);
        setAuth(updatedAuth);
        const nearby = await api.getNearbyMap(lat, lng);
        setMapData(nearby);
        toast(resolved ? `Location updated: ${resolved}` : 'Location updated.');
      } catch (err) {
        toast(err.message);
      }
    };
    if (navigator.geolocation) {
      navigator.geolocation.getCurrentPosition(
        (pos) => updateWithCoords(pos.coords.latitude, pos.coords.longitude),
        () => toast('Allow browser location access to update your position.'),
        { enableHighAccuracy: true, timeout: 10000, maximumAge: 30000 }
      );
    } else {
      toast('Location is unavailable in this browser.');
    }
  };

  const startChatWith = async (recipientId) => {
    if (!recipientId || recipientId === user?.userId) return;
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
  };

  const sendMessage = async (e) => {
    e.preventDefault();
    if (!chatText.trim() || !activeConvId) return;
    const text = chatText.trim();
    setChatText('');
    try {
      const sent = await api.sendMessageRest(activeConvId, text);
      setChatMessages((old) => (old.some((m) => m.messageId === sent.messageId) ? old : [...old, sent]));
      api.getInbox().then(setConversations).catch(() => {});
    } catch (err) {
      setChatText(text);
      toast(err.message);
    }
  };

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
      latitude: mapData?.centerLat ?? user.latitude ?? -33.8688,
      longitude: mapData?.centerLng ?? user.longitude ?? 151.2093,
      isYou: true,
    });
    return pins;
  }, [mapData, user]);

  const allChatContacts = useMemo(() => {
    if (!user) return [];
    const existingIds = new Set(conversations.map((c) => c.otherUserId));
    const source = chatContacts.length > 0
      ? chatContacts
      : [...(mapData?.volunteers || []), ...(mapData?.organizers || [])];
    return source.filter((p) => p.userId !== user.userId && !existingIds.has(p.userId));
  }, [chatContacts, mapData, conversations, user]);

  const totalUnread = conversations.reduce((sum, c) => sum + (c.unreadCount || 0), 0);
  const activeConversation = conversations.find((c) => c.conversationId === activeConvId) || conversations[0];
  const tabs = isOrg ? ['My requests', 'Nearby inventory', 'Ongoing'] : ['Requests', 'My offers', 'My inventory'];

  if (!user) {
    return (
      <div className={`auth-shell ${theme === 'night' ? 'theme-night' : ''}`}>
        <div className="auth-art">
          <a className="brand auth-brand" href="#home"><span className="brand-mark"><Icon name="heart" size={20}/></span><span>blanket<span className="brand-light">run</span></span></a>
          <div className="auth-art-copy">
            <span className="eyebrow">A COMMUNITY THAT CARES</span>
            <h1>Warmth is<br/>better <em>shared.</em></h1>
            <p>Bringing neighbors, volunteers, and local organizations together to make sure everyone has what they need.</p>
            <div className="auth-art-stats"><div><b>One community</b><small>showing up for each other</small></div><span>✳</span><div><b>Small acts</b><small>that make a big difference</small></div></div>
          </div>
          <div className="auth-art-footer">Made for neighbors, by neighbors <span>♡</span></div>
        </div>
        <main className="auth-main">
          <div className="auth-form-wrap">
            <div className="auth-form-top">
              <div className="auth-mobile-brand"><span className="brand-mark"><Icon name="heart" size={20}/></span><b>blanket<span className="brand-light">run</span></b></div>
              <button className="theme-toggle" onClick={() => setTheme(theme === 'day' ? 'night' : 'day')}><span>{theme === 'day' ? '☾' : '☀'}</span>{theme === 'day' ? 'Night' : 'Day'}</button>
            </div>
            {pendingVerification ? (
              <>
                <div className="auth-welcome">
                  <span className="eyebrow">EMAIL VERIFICATION</span>
                  <h2>Verify your email.</h2>
                  <p>We sent a verification code to your email. ({pendingVerification.email})</p>
                </div>
                <form className="auth-form" onSubmit={handleVerifyEmail}>
                  <label>
                    Verification code
                    <input
                      required
                      inputMode="numeric"
                      value={verificationCode}
                      onChange={(e) => setVerificationCode(e.target.value)}
                      placeholder="Enter 6-digit code"
                    />
                  </label>
                  <button className="primary-button full auth-submit" disabled={authBusy}>
                    {authBusy ? 'Verifying...' : 'Verify Email'} <Icon name="arrow" size={16}/>
                  </button>
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: '6px' }}>
                    <button type="button" className="text-button" disabled={authBusy} onClick={handleResendCode}>
                      Resend Code
                    </button>
                    <button
                      type="button"
                      className="text-button"
                      disabled={authBusy}
                      onClick={() => {
                        setPendingVerification(null);
                        setVerificationCode('');
                        setAuthMode('login');
                      }}
                    >
                      Back to Sign in
                    </button>
                  </div>
                </form>
              </>
            ) : (
              <>
                <div className="auth-welcome">
                  <span className="eyebrow">WELCOME TO BLANKET RUN</span>
                  <h2>{authMode === 'login' ? 'Good to have you back.' : 'Let’s make a difference.'}</h2>
                  <p>{authMode === 'login' ? 'Sign in to see how your community can help.' : 'Create an account and find your place in the community.'}</p>
                </div>
                <div className="auth-tabs">
                  <button className={authMode === 'login' ? 'active' : ''} onClick={() => setAuthMode('login')}>Sign in</button>
                  <button className={authMode === 'register' ? 'active' : ''} onClick={() => setAuthMode('register')}>Create account</button>
                </div>
                <form className="auth-form" onSubmit={handleAuthSubmit}>
                  {authMode === 'register' && (
                    <>
                      <label>Your name<input required value={authName} onChange={(e) => setAuthName(e.target.value)} placeholder="e.g. Alex Morgan"/></label>
                      <label>Phone number<input required type="tel" value={authPhone} onChange={(e) => setAuthPhone(e.target.value)} placeholder="(555) 000-0000"/></label>
                    </>
                  )}
                  <label>Email address<input required type="email" value={authEmail} onChange={(e) => setAuthEmail(e.target.value)} placeholder="you@example.com"/></label>
                  <label>Password<input required type="password" minLength={authMode === 'register' ? 8 : 6} value={authPassword} onChange={(e) => setAuthPassword(e.target.value)} placeholder={authMode === 'register' ? '8+ chars (A-z, 0-9, symbol)' : 'Enter your password'}/></label>
                  {authMode === 'register' && (
                    <>
                      <LocationPicker
                        value={authLocation}
                        selectedLocation={selectedLocation}
                        onTextChange={setAuthLocation}
                        onConfirm={setSelectedLocation}
                      />
                      <fieldset className="role-choice">
                        <legend>I’m joining as a...</legend>
                        <div>
                          <button type="button" className={authRole === 'Volunteer' ? 'selected' : ''} onClick={() => setAuthRole('Volunteer')}><span className="role-choice-icon">♡</span><b>Volunteer</b><small>Share what you can</small></button>
                          <button type="button" className={authRole === 'Organizer' ? 'selected' : ''} onClick={() => setAuthRole('Organizer')}><span className="role-choice-icon">✳</span><b>Organizer</b><small>Coordinate community needs</small></button>
                        </div>
                      </fieldset>
                    </>
                  )}
                  <button className="primary-button full auth-submit" disabled={authBusy}>
                    {authBusy ? 'Please wait...' : authMode === 'login' ? 'Sign in' : 'Create my account'} <Icon name="arrow" size={16}/>
                  </button>
                </form>
              </>
            )}
            <p className="auth-terms">By continuing, you agree to help make your community a little warmer.</p>
          </div>
        </main>
        {notice && <div className="toast">✳ &nbsp;{notice}</div>}
      </div>
    );
  }

  return (
    <div className={`app-shell ${theme === 'night' ? 'theme-night' : ''}`}>
      <header className="topbar">
        <a className="brand" href="#home" aria-label="Blanket Run home"><span className="brand-mark"><Icon name="heart" size={20}/></span><span>blanket<span className="brand-light">run</span></span></a>
        <div className="top-center"><span className="live-dot"/> Community map <span className="top-divider">/</span> <Icon name="pin" size={15}/> <span>{user.location}</span></div>
        <div className="top-actions">
          <span className="account-role"><i className="role-indicator"/> {roleLabel}</span>
          <button className="theme-toggle" onClick={() => setTheme(theme === 'day' ? 'night' : 'day')}><span>{theme === 'day' ? '☾' : '☀'}</span>{theme === 'day' ? 'Night' : 'Day'}</button>
          <button className="avatar-button" onClick={() => setProfileOpen(true)} aria-label="Open profile">{user.initials}</button>
        </div>
      </header>

      <main className="workspace">
        <MapArea
          user={user}
          mapPins={mapPins}
          totalUnread={totalUnread}
          onOpenChat={() => setChatOpen(true)}
          onLocateMe={handleLocateMe}
          onSelectPin={(p) => startChatWith(p.id)}
          toast={toast}
        />

        <aside className="activity-panel">
          <div className="panel-head">
            <div><div className="eyebrow">YOUR COMMUNITY</div><h2>{isOrg ? 'Organizer desk' : 'Volunteer hub'}</h2></div>
            <button className="icon-button search-button" aria-label="Refresh" onClick={() => loadDashboard(user)}><span>↻</span></button>
          </div>
          <div className="welcome-strip"><span className="welcome-icon">✳</span><span><b>A little help goes a long way.</b><small>Thanks for being part of this.</small></span></div>
          <div className="panel-tabs">
            {tabs.map((tab) => (
              <button key={tab} className={panel === tab ? 'active' : ''} onClick={() => setPanel(tab)}>
                {tab}{tab === 'Requests' && !isOrg && <i>{requests.length}</i>}
              </button>
            ))}
          </div>

          <div className="panel-content">
            {panel === 'Requests' && !isOrg && (
              <>
                <div className="section-intro"><div><h3>Needs near you</h3><p>Small acts, big warmth.</p></div><button className="text-button" onClick={() => loadDashboard(user)}>Refresh <Icon name="arrow" size={14}/></button></div>
                {requests.map((r) => (
                  <article className="request-card" key={r.id}>
                    <div className="card-topline">
                      <span className={`org-avatar ${r.color || 'sage'}`}>{r.initials}</span>
                      <span className="org-details"><b>{r.org}</b><small><Icon name="pin" size={12}/>{r.distance} away</small></span>
                      <button className="more-button" onClick={() => { setActiveRequest(r); setModal('details'); }} aria-label="Request details">···</button>
                    </div>
                    <h4>{r.title}</h4>
                    <p className="request-note">{r.note}</p>
                    {r.imageUrls?.length > 0 && (
                      <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', marginBottom: '10px' }}>
                        {r.imageUrls.map((key) => <AuthImage key={key} objectKey={key} alt={r.title} />)}
                      </div>
                    )}
                    <div className="request-progress">
                      <div className="progress-label"><span><b>{r.amount}</b> still needed</span><span>{r.original} requested</span></div>
                      <div className="progress-track"><span style={{ width: `${Math.max(8, (1 - r.amount / r.original) * 100)}%` }}/></div>
                    </div>
                    <div className="request-footer">
                      <span className="location-label"><Icon name="pin" size={13}/>{r.address}</span>
                      <button className="primary-button small" onClick={() => openClaim(r)}>I can help <Icon name="arrow" size={14}/></button>
                    </div>
                  </article>
                ))}
              </>
            )}

            {panel === 'My offers' && !isOrg && (
              <>
                <div className="section-intro"><div><h3>Your offers</h3><p>Every delivery makes a difference.</p></div></div>
                {deliveries.length ? deliveries.map((d) => (
                  <article className="request-card offer-card" key={d.deliveryId}>
                    <div className="offer-status">
                      <span className="status-dot"/>
                      {d.status === 'PENDING_APPROVAL' ? 'Awaiting organizer approval'
                        : d.status === 'PENDING_DELIVERY' ? 'Accepted · Out for delivery'
                        : d.status === 'REJECTED' ? 'Declined by organizer'
                        : d.status === 'COMPLETED' ? 'Delivered'
                        : d.status.replace(/_/g, ' ')}
                    </div>
                    <h4>{d.title}</h4>
                    <p className="request-note">{d.org} · {d.amount} items offered</p>
                    {(d.status === 'PENDING_APPROVAL' || d.status === 'PENDING_DELIVERY') && (
                      <button className="text-button" onClick={() => handleWithdrawDelivery(d.deliveryId)}>Withdraw offer <Icon name="arrow" size={14}/></button>
                    )}
                  </article>
                )) : (
                  <div className="empty-state"><span>♡</span><h3>No offers yet</h3><p>When you offer to help with a request, you’ll find it here.</p><button className="text-button" onClick={() => setPanel('Requests')}>Explore requests <Icon name="arrow" size={14}/></button></div>
                )}

                {claims.length > 0 && (
                  <>
                    <div className="section-intro"><div><h3>Incoming inventory claims</h3><p>Organizers requesting your items.</p></div></div>
                    {claims.map((c) => (
                      <article className="request-card offer-card" key={c.claimId}>
                        <div className="offer-status">
                          <span className="status-dot"/>
                          {c.status === 'PENDING_APPROVAL' ? 'Awaiting your approval'
                            : c.status === 'APPROVED_PENDING_DELIVERY' ? 'Accepted · Out for delivery'
                            : c.status === 'COMPLETED' ? 'Delivered'
                            : c.status === 'REJECTED' ? 'Declined'
                            : c.status.replace(/_/g, ' ')}
                        </div>
                        <h4>{c.title}</h4>
                        <p className="request-note">{c.amount} items claimed</p>
                        {c.status === 'PENDING_APPROVAL' && (
                          <div className="request-footer">
                            <button className="text-button" onClick={() => handleRejectClaim(c.claimId)}>Decline</button>
                            <button className="primary-button small" onClick={() => handleApproveClaim(c.claimId)}>Approve</button>
                          </div>
                        )}
                      </article>
                    ))}
                  </>
                )}
              </>
            )}

            {panel === 'My inventory' && !isOrg && (
              <>
                <div className="section-intro"><div><h3>Your inventory</h3><p>Things you’re ready to share.</p></div><button className="round-add" onClick={() => { setNewTitle(''); setNewAmount(''); setNewNote(''); setSelectedFiles([]); setModal('addInventory'); }} aria-label="Add inventory"><Icon name="plus" size={17}/></button></div>
                {inventory.map((item) => (
                  <article className="inventory-card" key={item.id}>
                    <div className="item-illustration">{item.icon || '▰'}</div>
                    <div className="inventory-info"><h4>{item.title}</h4><p>{item.amount} {item.unit} · {item.location}</p><small>{item.note}</small></div>
                    <button className="more-button" onClick={() => handleDeleteInventory(item.id)} aria-label="Remove item">✕</button>
                  </article>
                ))}
              </>
            )}

            {panel === 'My requests' && isOrg && (
              <>
                <div className="section-intro"><div><h3>Your requests</h3><p>Keep track of community needs.</p></div><button className="round-add" onClick={() => { setNewTitle(''); setNewAmount(''); setNewNote(''); setSelectedFiles([]); setModal('newRequest'); }} aria-label="Create request"><Icon name="plus" size={17}/></button></div>
                {requests.map((r) => (
                  <article className="request-card" key={r.id}>
                    <div className="offer-status"><span className="status-dot"/> {r.status}</div>
                    <h4>{r.title}</h4>
                    <p className="request-note">{r.amount} of {r.original} still needed · {r.address}</p>
                    <div className="request-footer"><span className="location-label">{r.address}</span><button className="text-button" onClick={() => { setActiveRequest(r); setModal('details'); }}>Details <Icon name="arrow" size={14}/></button></div>
                  </article>
                ))}
                <button className="outline-button wide" onClick={() => { setNewTitle(''); setNewAmount(''); setNewNote(''); setSelectedFiles([]); setModal('newRequest'); }}><Icon name="plus" size={16}/> Post a new request</button>
              </>
            )}

            {panel === 'Nearby inventory' && isOrg && (
              <>
                <div className="section-intro"><div><h3>Available nearby</h3><p>Community items ready to share.</p></div></div>
                {inventory.map((item) => (
                  <article className="inventory-card" key={item.id}>
                    <div className="item-illustration">{item.icon || '▰'}</div>
                    <div className="inventory-info">
                      <h4>{item.title}</h4>
                      <p>{item.amount} {item.unit} · {item.location}</p>
                      <small>{item.note}</small>
                      <div style={{ display: 'flex', gap: '10px' }}>
                        <button className="text-button claim-inventory" onClick={() => { setActiveInventory(item); setAmount(1); setModal('claimInventory'); }}>Ask to claim <Icon name="arrow" size={14}/></button>
                        <button className="text-button claim-inventory" onClick={() => startChatWith(item.volunteerId)}>Message</button>
                      </div>
                    </div>
                  </article>
                ))}
              </>
            )}

            {panel === 'Ongoing' && isOrg && (
              <>
                {deliveries.length === 0 && claims.length === 0 ? (
                  <div className="empty-state"><span>✳</span><h3>Deliveries in motion</h3><p>Once volunteers accept your request, their delivery updates will show here.</p><button className="text-button" onClick={() => setPanel('My requests')}>Back to requests <Icon name="arrow" size={14}/></button></div>
                ) : (
                  <>
                    {deliveries.map((d) => (
                      <article className="request-card offer-card" key={d.deliveryId}>
                        <div className="offer-status">
                          <span className="status-dot"/>
                          {d.status === 'PENDING_APPROVAL' ? 'Incoming volunteer offer' : 'Accepted · Out for delivery'}
                        </div>
                        <h4>{d.title} ({d.amount} items)</h4>
                        <p className="request-note">
                          <b>{d.volunteerName || 'Volunteer'}</b>
                          {d.volunteerLocation ? ` · ${d.volunteerLocation}` : ''}
                          {d.volunteerPhone ? ` · ${d.volunteerPhone}` : ''}
                        </p>
                        {d.status === 'PENDING_APPROVAL' ? (
                          <div className="request-footer">
                            <button className="text-button" onClick={() => handleRejectOffer(d.deliveryId)}>Decline</button>
                            <button className="primary-button small" onClick={() => handleApproveOffer(d.deliveryId)}>Accept</button>
                          </div>
                        ) : (
                          <div className="request-footer">
                            <button className="text-button" onClick={() => startChatWith(d.volunteerId)}>Message</button>
                            <button className="primary-button small" onClick={() => handleMarkDelivered(d.deliveryId)}>Mark Delivered</button>
                          </div>
                        )}
                      </article>
                    ))}
                    {claims.map((c) => (
                      <article className="request-card offer-card" key={c.claimId}>
                        <div className="offer-status">
                          <span className="status-dot"/>
                          {c.status === 'PENDING_APPROVAL' ? 'Awaiting volunteer approval'
                            : c.status === 'APPROVED_PENDING_DELIVERY' ? 'Approved · Out for delivery'
                            : c.status === 'COMPLETED' ? 'Delivered'
                            : c.status.replace(/_/g, ' ')}
                        </div>
                        <h4>{c.title}</h4>
                        <p className="request-note">{c.amount} items claimed</p>
                        {c.status === 'APPROVED_PENDING_DELIVERY' && (
                          <div className="request-footer">
                            <button className="primary-button small" onClick={() => handleMarkClaimDelivered(c.claimId)}>Mark Delivered</button>
                          </div>
                        )}
                      </article>
                    ))}
                  </>
                )}
              </>
            )}
          </div>

          <div className="panel-bottom">
            <div className="bottom-note"><span>♡</span><p><b>Made possible by people like you.</b><small>Every neighbor counts.</small></p></div>
            <button className="profile-row" onClick={() => setProfileOpen(true)}>
              <span className="avatar-small">{user.initials}</span>
              <span><b>{user.name}</b><small>{roleLabel} · {user.location}</small></span>
              <span className="profile-chevron">↗</span>
            </button>
          </div>
        </aside>
      </main>

      {profileOpen && (
        <>
          <button className="scrim" onClick={() => setProfileOpen(false)} aria-label="Close profile"/>
          <aside className="profile-drawer">
            <div className="drawer-head"><div><span className="eyebrow">YOUR ACCOUNT</span><h2>Your profile</h2></div><button className="icon-button" onClick={() => setProfileOpen(false)} aria-label="Close"><Icon name="close"/></button></div>
            <div className="profile-hero"><span className="avatar-large">{user.initials}</span><h3>{user.name}</h3><p>{roleLabel} · {user.location}</p><button className="outline-button" onClick={openEditProfile}>Edit profile</button></div>
            <div className="profile-fields">
              <div><small>EMAIL ADDRESS</small><b>{user.email}</b></div>
              <div><small>PHONE NUMBER</small><b>{user.phone}</b></div>
              <div><small>YOUR LOCATION</small><b><Icon name="pin" size={14}/> {user.location}</b></div>
              <div><small>ACCOUNT TYPE</small><b>{roleLabel}</b></div>
            </div>
            <button className="signout-button" onClick={handleSignOut}>Sign out</button>
          </aside>
        </>
      )}

      {chatOpen && (
        <>
          <button className="scrim" onClick={() => setChatOpen(false)} aria-label="Close messages"/>
          <section className="chat-drawer">
            <div className="drawer-head"><div><span className="eyebrow">YOUR INBOX</span><h2>Messages <span className="inbox-count">{totalUnread}</span></h2></div><button className="icon-button" onClick={() => setChatOpen(false)} aria-label="Close"><Icon name="close"/></button></div>
            <div className="chat-list">
              {conversations.map((c) => (
                <button key={c.conversationId} className={`chat-person ${c.conversationId === activeConvId ? 'active-chat' : ''}`} onClick={() => setActiveConvId(c.conversationId)}>
                  <span className={`org-avatar ${c.otherUserColor || 'sage'}`}>{c.otherUserInitials}</span>
                  <span><b>{c.otherUserName}</b><small>{c.lastMessage || 'Start chatting...'}</small></span>
                  <time>{c.unreadCount > 0 ? `${c.unreadCount} new` : ''}</time>
                </button>
              ))}
              {allChatContacts.map((p) => (
                <button key={p.userId} className="chat-person" onClick={() => startChatWith(p.userId)}>
                  <span className={`org-avatar ${p.role === 'ORGANIZER' ? 'rose' : 'sage'}`}>{p.initials}</span>
                  <span><b>{p.name}</b><small>{p.role === 'ORGANIZER' ? 'Organizer' : 'Volunteer'} · Click to chat</small></span>
                  <time>+</time>
                </button>
              ))}
              {conversations.length === 0 && allChatContacts.length === 0 && (
                <p style={{ padding: '12px', opacity: 0.7 }}>No community members available yet.</p>
              )}
            </div>
            {activeConversation && (
              <div className="chat-thread-head">
                <span className={`org-avatar ${activeConversation.otherUserColor || 'sage'}`}>{activeConversation.otherUserInitials}</span>
                <span><b>{activeConversation.otherUserName}</b><small><i className="status-dot"/> Real-time chat</small></span>
              </div>
            )}
            <div className="chat-thread">
              <div className="date-separator">MESSAGES</div>
              {chatMessages.map((m) => (
                <div className={`message ${m.senderId === user.userId ? 'sent' : 'received'}`} key={m.messageId}>
                  {m.content}
                  <small>{new Date(m.createdAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}</small>
                </div>
              ))}
            </div>
            <form className="chat-compose" onSubmit={sendMessage}><input value={chatText} onChange={(e) => setChatText(e.target.value)} placeholder="Write a message..."/><button className="send-button" aria-label="Send message">↗</button></form>
          </section>
        </>
      )}

      {modal && (
        <div className="modal-backdrop" onMouseDown={(e) => { if (e.target === e.currentTarget) setModal(''); }}>
          <div className="modal-card">
            <div className="modal-head">
              <div>
                <span className="eyebrow">{modal === 'claim' || modal === 'claimInventory' ? 'LEND A HAND' : modal === 'details' ? 'REQUEST DETAILS' : modal === 'editProfile' ? 'YOUR ACCOUNT' : 'COMMUNITY BOARD'}</span>
                <h2>{modal === 'claim' ? 'Offer to help' : modal === 'claimInventory' ? 'Request inventory' : modal === 'details' ? activeRequest?.title : modal === 'newRequest' ? 'Post a request' : modal === 'editProfile' ? 'Edit profile' : 'Add to inventory'}</h2>
              </div>
              <button className="icon-button" onClick={() => setModal('')} aria-label="Close"><Icon name="close"/></button>
            </div>

            {modal === 'claim' && activeRequest && (
              <>
                <p className="modal-copy">Let {activeRequest.org} know how many <b>{activeRequest.title.toLowerCase()}</b> you can provide. You’ll coordinate delivery directly with them.</p>
                <div className="amount-picker">
                  <div><b>How many can you offer?</b><small>{activeRequest.amount} still needed</small></div>
                  <div className="stepper">
                    <button type="button" onClick={() => setAmount(Math.max(1, Number(amount) - 1))}>−</button>
                    <input type="number" min="1" max={activeRequest.amount} value={amount} onChange={(e) => setAmount(Math.min(activeRequest.amount, Math.max(1, Number(e.target.value))))}/>
                    <button type="button" onClick={() => setAmount(Math.min(activeRequest.amount, Number(amount) + 1))}>+</button>
                  </div>
                </div>
                <div className="privacy-note"><span>✳</span><p>Your contact details will be shared with the organizer after they confirm your offer.</p></div>
                <button className="primary-button full" disabled={busy} onClick={claimRequest}>Send my offer <Icon name="arrow" size={16}/></button>
              </>
            )}

            {modal === 'claimInventory' && activeInventory && (
              <>
                <p className="modal-copy">Request <b>{activeInventory.title.toLowerCase()}</b> from this volunteer.</p>
                <div className="amount-picker">
                  <div><b>How many do you need?</b><small>{activeInventory.amount} available</small></div>
                  <div className="stepper">
                    <button type="button" onClick={() => setAmount(Math.max(1, Number(amount) - 1))}>−</button>
                    <input type="number" min="1" max={activeInventory.amount} value={amount} onChange={(e) => setAmount(Math.min(activeInventory.amount, Math.max(1, Number(e.target.value))))}/>
                    <button type="button" onClick={() => setAmount(Math.min(activeInventory.amount, Number(amount) + 1))}>+</button>
                  </div>
                </div>
                <button className="primary-button full" disabled={busy} onClick={submitInventoryClaim}>Send claim request <Icon name="arrow" size={16}/></button>
              </>
            )}

            {modal === 'details' && activeRequest && (
              <>
                <div className="detail-org"><span className={`org-avatar ${activeRequest.color || 'sage'}`}>{activeRequest.initials}</span><span><b>{activeRequest.org}</b><small><Icon name="pin" size={12}/>{activeRequest.distance} away · {activeRequest.address}</small></span></div>
                <p className="modal-copy">{activeRequest.note}</p>
                {activeRequest.imageUrls?.length > 0 && (
                  <div style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', marginBottom: '12px' }}>
                    {activeRequest.imageUrls.map((key) => <AuthImage key={key} objectKey={key} alt={activeRequest.title} />)}
                  </div>
                )}
                <div className="request-progress detail-progress"><div className="progress-label"><span><b>{activeRequest.amount}</b> still needed</span><span>{activeRequest.original} requested</span></div><div className="progress-track"><span style={{ width: `${Math.max(8, (1 - activeRequest.amount / activeRequest.original) * 100)}%` }}/></div></div>
                <div className="detail-contact"><Icon name="clock"/><span>Flexible drop-off times</span><span>·</span><span>{activeRequest.phone}</span></div>
                {isOrg && activeRequest.organizerId === user.userId ? (
                  <button className="outline-button wide" onClick={() => handleCancelRequest(activeRequest.id)}>Cancel request</button>
                ) : (
                  <div style={{ display: 'flex', gap: '8px' }}>
                    <button className="outline-button" onClick={() => startChatWith(activeRequest.organizerId)}>Message</button>
                    {!isOrg && <button className="primary-button full" onClick={() => openClaim(activeRequest)}>I can help <Icon name="arrow" size={16}/></button>}
                  </div>
                )}
              </>
            )}

            {(modal === 'newRequest' || modal === 'addInventory') && (
              <form className="create-form" onSubmit={modal === 'newRequest' ? addRequest : addInventory}>
                <p className="modal-copy">{modal === 'newRequest' ? 'Tell nearby volunteers what your organization needs.' : 'Let nearby organizations know what you can share.'}</p>
                <label>Item or resource<input required value={newTitle} onChange={(e) => setNewTitle(e.target.value)} placeholder="e.g. Winter blankets"/></label>
                <label>Quantity<input required type="number" min="1" value={newAmount} onChange={(e) => setNewAmount(e.target.value)} placeholder="How many?"/></label>
                <label>Note (optional)<textarea value={newNote} onChange={(e) => setNewNote(e.target.value)} placeholder="Add a little more detail..." rows="3"/></label>
                <label className="upload-placeholder" style={{ cursor: 'pointer' }}>
                  ＋ <span>{selectedFiles.length ? `${selectedFiles.length} image(s) selected` : 'Add photos'} <small>Optional · up to 3 images (JPEG/PNG/WebP)</small></span>
                  <input type="file" multiple accept="image/jpeg,image/png,image/webp" onChange={handleFilePick} style={{ display: 'none' }}/>
                </label>
                <div className="privacy-note"><span><Icon name="pin" size={16}/></span><p>Your location and contact details will be visible to the community.</p></div>
                <button className="primary-button full" disabled={busy}>{busy ? 'Saving...' : modal === 'newRequest' ? 'Post request' : 'Add to inventory'} <Icon name="arrow" size={16}/></button>
              </form>
            )}

            {modal === 'editProfile' && (
              <form className="create-form" onSubmit={saveProfile}>
                <label>Your name<input required value={editName} onChange={(e) => setEditName(e.target.value)}/></label>
                <label>Phone number<input required value={editPhone} onChange={(e) => setEditPhone(e.target.value)}/></label>
                <label>Location<input required value={editLocation} onChange={(e) => setEditLocation(e.target.value)}/></label>
                <button className="primary-button full" disabled={busy}>{busy ? 'Saving...' : 'Save profile'}</button>
              </form>
            )}
          </div>
        </div>
      )}

      {notice && <div className="toast">✳ &nbsp;{notice}</div>}
    </div>
  );
}
