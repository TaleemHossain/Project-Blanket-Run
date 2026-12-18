import { useState } from 'react';
import './prototype.css';

const authStartUrl = import.meta.env.VITE_AUTH_START_URL;

function HeartMark() {
  return (
    <svg viewBox="0 0 24 24" aria-hidden="true">
      <path d="M20.8 8.7c0 5.1-8.8 10-8.8 10S3.2 13.8 3.2 8.7A4.7 4.7 0 0 1 12 6a4.7 4.7 0 0 1 8.8 2.7Z" />
    </svg>
  );
}

function ArrowIcon() {
  return (
    <svg viewBox="0 0 20 20" aria-hidden="true">
      <path d="M3.5 10h12m-5-5 5 5-5 5" />
    </svg>
  );
}

function Snowflake() {
  return (
    <svg viewBox="0 0 48 48" aria-hidden="true">
      <path d="M24 4v40M6.7 14l34.6 20M6.7 34 41.3 14M18 8l6 6 6-6M18 40l6-6 6 6M8 20l8-1 2-8M40 28l-8 1-2 8M8 28l8 1 2 8M40 20l-8-1-2-8" />
    </svg>
  );
}

export default function PrototypeApp() {
  const [handoffMode, setHandoffMode] = useState('');

  function startSignIn(mode) {
    if (authStartUrl) {
      window.location.assign(authStartUrl);
      return;
    }

    setHandoffMode(mode);
  }

  function closeHandoff(event) {
    if (event.target === event.currentTarget) setHandoffMode('');
  }

  return (
    <div className="brp-shell">
      <header className="brp-header">
        <a className="brp-brand" href="#home" aria-label="Blanket Run home">
          <span className="brp-brand-mark"><HeartMark /></span>
          <span>blanket<span className="brp-brand-light">run</span></span>
        </a>

        <nav className="brp-nav" aria-label="Main navigation">
          <a href="#how-it-works">How it works</a>
          <a href="#community">Our community</a>
        </nav>

        <div className="brp-header-actions">
          <button
            className="brp-text-button"
            type="button"
            onClick={() => startSignIn('signin')}
          >
            Sign in
          </button>
          <button
            className="brp-button brp-button-small"
            type="button"
            onClick={() => startSignIn('register')}
          >
            Join the community <ArrowIcon />
          </button>
        </div>
      </header>

      <main id="home">
        <section className="brp-hero" aria-labelledby="brp-hero-title">
          <div className="brp-hero-copy">
            <div className="brp-eyebrow">
              <span className="brp-eyebrow-dot" /> A little help, close to home
            </div>
            <h1 id="brp-hero-title">
              Warmth goes farther <em>when we share it.</em>
            </h1>
            <p className="brp-hero-description">
              Blanket Run brings volunteers and local organizations together to
              get winter essentials where they’re needed most.
            </p>

            <div className="brp-hero-actions">
              <button
                className="brp-button"
                type="button"
                onClick={() => startSignIn('register')}
              >
                Create an account <ArrowIcon />
              </button>
              <button
                className="brp-button brp-button-outline"
                type="button"
                onClick={() => startSignIn('signin')}
              >
                Sign in
              </button>
            </div>

            <div className="brp-note">
              <span className="brp-note-avatars" aria-hidden="true">
                <i>J</i><i>M</i><i>A</i>
              </span>
              <span>Good things happen when neighbors show up.</span>
            </div>
          </div>

          <div className="brp-hero-art" aria-label="Winter essentials ready to share">
            <div className="brp-art-halo" />
            <div className="brp-snowflake brp-snowflake-one"><Snowflake /></div>
            <div className="brp-snowflake brp-snowflake-two"><Snowflake /></div>
            <div className="brp-art-label brp-art-label-top">
              <span className="brp-live-dot" /> COMMUNITY PICKUP
            </div>

            <div className="brp-blanket-stack" aria-hidden="true">
              <div className="brp-blanket brp-blanket-back" />
              <div className="brp-blanket brp-blanket-middle" />
              <div className="brp-blanket brp-blanket-front">
                <span className="brp-blanket-stitch" />
              </div>
              <div className="brp-scarf" />
            </div>

            <div className="brp-floating-card brp-request-preview">
              <div className="brp-preview-heading">
                <span className="brp-preview-icon">♡</span>
                <span><small>NEIGHBORHOOD REQUEST</small><b>Harbor House</b></span>
                <span className="brp-preview-distance">1.2 mi</span>
              </div>
              <div className="brp-preview-item">
                <span>Winter blankets</span><b>24 needed</b>
              </div>
              <div className="brp-progress"><span /></div>
              <div className="brp-preview-footer">
                <span>Small acts make a big difference.</span>
                <span className="brp-mini-arrow"><ArrowIcon /></span>
              </div>
            </div>

            <div className="brp-art-label brp-art-label-bottom">
              <span className="brp-pin-dot" /> A warmer winter, together
            </div>
          </div>
        </section>

        <section className="brp-community" id="community" aria-label="Our community">
          <div className="brp-community-copy">
            <span className="brp-section-kicker">ONE COMMUNITY, MANY SMALL ACTS</span>
            <h2>Every warm hand makes a difference.</h2>
          </div>
          <div className="brp-community-stats">
            <div><b>For neighbors</b><span>Find help nearby</span></div>
            <div><b>For volunteers</b><span>Share what you can</span></div>
            <div><b>For organizers</b><span>Coordinate what’s needed</span></div>
          </div>
        </section>

        <section className="brp-steps" id="how-it-works" aria-labelledby="brp-steps-title">
          <div className="brp-steps-heading">
            <span className="brp-section-kicker">MADE FOR NEIGHBORS, BY NEIGHBORS</span>
            <h2 id="brp-steps-title">A simple way to show up.</h2>
          </div>
          <div className="brp-step-grid">
            <article className="brp-step-card">
              <span className="brp-step-number">01</span>
              <h3>Find your community</h3>
              <p>See local requests and offers from people and organizations nearby.</p>
            </article>
            <article className="brp-step-card">
              <span className="brp-step-number">02</span>
              <h3>Share what you can</h3>
              <p>Offer supplies, coordinate a pickup, or let neighbors know what’s needed.</p>
            </article>
            <article className="brp-step-card">
              <span className="brp-step-number">03</span>
              <h3>Make warmth happen</h3>
              <p>Connect with each other and help winter essentials reach the right hands.</p>
            </article>
          </div>
        </section>
      </main>

      <footer className="brp-footer">
        <a className="brp-brand brp-brand-footer" href="#home">
          <span className="brp-brand-mark"><HeartMark /></span>
          <span>blanket<span className="brp-brand-light">run</span></span>
        </a>
        <span>Small acts. Shared warmth.</span>
        <button className="brp-footer-link" type="button" onClick={() => startSignIn('signin')}>
          Sign in <ArrowIcon />
        </button>
      </footer>

      {handoffMode && (
        <div className="brp-handoff-backdrop" onMouseDown={closeHandoff}>
          <section
            className="brp-handoff-card"
            role="dialog"
            aria-modal="true"
            aria-labelledby="brp-handoff-title"
          >
            <button
              className="brp-close-button"
              type="button"
              aria-label="Close"
              onClick={() => setHandoffMode('')}
            >
              ×
            </button>
            <span className="brp-handoff-mark"><HeartMark /></span>
            <span className="brp-section-kicker">SECURE ACCOUNT ACCESS</span>
            <h2 id="brp-handoff-title">
              {handoffMode === 'register' ? 'Create your account' : 'Welcome back'}
            </h2>
            <p>
              In the connected app, you’ll continue to Cognito to sign in or
              create an account. Your password stays with Cognito.
            </p>
            <div className="brp-handoff-flow">
              <span className="brp-handoff-step">1</span>
              <span><b>Continue to secure sign-in</b><small>Cognito verifies your account</small></span>
              <ArrowIcon />
              <span className="brp-handoff-step brp-handoff-step-last">2</span>
              <span><b>Return to Blanket Run</b><small>Spring opens your community app</small></span>
            </div>
            <div className="brp-prototype-note">
              <b>Prototype preview</b>
              <span>Set <code>VITE_AUTH_START_URL</code> to the Spring login endpoint to enable the real handoff.</span>
            </div>
            <button className="brp-button brp-handoff-done" type="button" onClick={() => setHandoffMode('')}>
              Back to Blanket Run
            </button>
          </section>
        </div>
      )}
    </div>
  );
}
