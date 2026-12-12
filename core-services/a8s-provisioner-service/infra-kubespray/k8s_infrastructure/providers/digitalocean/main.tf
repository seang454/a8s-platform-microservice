terraform {
  required_version = ">= 1.6.0"

  required_providers {
    digitalocean = {
      source  = "digitalocean/digitalocean"
      version = "~> 2.34"
    }
  }
}

# Reads DIGITALOCEAN_TOKEN automatically from environment
provider "digitalocean" {}

locals {
  short_id       = substr(lower(replace(var.cluster_id, "/[^a-zA-Z0-9]/", "")), 0, 8)
  safe_cluster   = lower(replace(var.cluster_name, "/[^a-zA-Z0-9-]/", "-"))
  cluster_prefix = "a8s-${local.short_id}"
}

module "digitalocean_cluster" {
  source = "../../modules/digitalocean-kubespray-cluster"

  enabled                    = (var.control_plane_count + var.worker_count) > 0
  cluster_name               = local.safe_cluster
  instance_name_prefix       = local.cluster_prefix
  control_plane_count        = var.control_plane_count
  control_plane_index_offset = var.control_plane_index_offset
  control_plane_sizes        = [var.control_plane_instance_type]
  worker_count               = var.worker_count
  index_offset               = var.worker_index_offset
  region                     = var.region_code
  regions                    = try(var.provider_config.regions, [var.region_code])
  auto_discover_up_regions   = try(var.provider_config.auto_discover_up_regions, true)
  worker_sizes               = [var.worker_instance_type]
  vpc_uuid                   = try(var.provider_config.vpc_uuid, null)
  allocate_reserved_ips      = try(var.provider_config.allocate_reserved_ips, false)
  ssh_user                   = var.ssh_user
  ssh_public_key             = var.ssh_public_key
  ssh_source_ranges          = try(var.provider_config.ssh_source_ranges, ["0.0.0.0/0"])
  wireguard_source_ranges    = var.enable_wireguard_firewall ? ["0.0.0.0/0"] : []
  custom_firewall_rules = [
    {
      name          = "ingress-http-https"
      protocol      = "tcp"
      ports         = ["80", "443"]
      source_ranges = ["0.0.0.0/0"]
      target        = "all"
    }
  ]

  tags = [
    "managed-by-a8s",
    local.cluster_prefix
  ]
}
