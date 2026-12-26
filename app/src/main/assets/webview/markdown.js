// The surrounding Compose list owns vertical scrolling, including fragment links.
document.addEventListener('click', event => {
    const link = event.target.closest('a[href]')
    if (!link || !link.hash || link.origin !== location.origin ||
        link.pathname !== location.pathname || link.search !== location.search) return

    event.preventDefault()
    let id
    try {
        id = decodeURIComponent(link.hash.slice(1))
    } catch {
        return
    }
    const target = document.getElementById(id) || document.getElementById(id.toLowerCase()) ||
        document.getElementById('user-content-' + id) || document.getElementById('user-content-' + id.toLowerCase()) ||
        document.getElementsByName(id)[0]
    if (!target) return

    for (let parent = target.parentElement; parent; parent = parent.parentElement) {
        if (parent.tagName === 'DETAILS') parent.open = true
    }
    const heading = target.closest('.markdown-heading') || target
    const y = heading.getBoundingClientRect().top + window.scrollY
    location.href = 'lsposed-anchor:' + Math.round(y * window.devicePixelRatio)
})

// Inline scripts in module HTML stay blocked. Initialize each CDN slot once here.
for (const slot of document.querySelectorAll('aside.ad-slot-readme ins.adsbygoogle[data-ad-slot]')) {
    if (!slot.hasAttribute('data-adsbygoogle-status')) {
        (window.adsbygoogle = window.adsbygoogle || []).push({})
    }
}
