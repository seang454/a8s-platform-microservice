terraform {
  required_version = ">= 1.6.0"

  required_providers {
    google = {
      source  = "hashicorp/google"
      version = "~> 5.0"
    }
  }
}

# Reads GOOGLE_APPLICATION_CREDENTIALS & GOOGLE_PROJECT automatically from environment
provider "google" {
  project = try(var.provider_config.project_id, null)
  region  = replace(var.region_code, "/-[a-z]$/", "")
}

locals {
  short_id       = substr(lower(replace(var.cluster_id, "/[^a-zA-Z0-9]/", "")), 0, 8)
  safe_cluster   = lower(replace(var.cluster_name, "/[^a-zA-Z0-9-]/", "-"))
  cluster_prefix = "a8s-${local.short_id}"
}

module "gcp_cluster" {
  source = "../../modules/gcp-kubespray-cluster"

  enabled                         = (var.control_plane_count + var.worker_count) > 0
  cluster_name                    = local.safe_cluster
  instance_name_prefix            = local.cluster_prefix
  placement_index                 = var.placement_index
  enable_cloud_nat                = var.enable_cloud_nat
  control_plane_count             = var.control_plane_count
  control_plane_index_offset      = var.control_plane_index_offset
  worker_count                    = var.worker_count
  worker_index_offset             = var.worker_index_offset
  zone                            = var.region_code
  zones                           = try(var.provider_config.zones, [var.region_code])
  auto_discover_up_zones          = try(var.provider_config.auto_discover_up_zones, true)
  fallback_regions                = try(var.provider_config.fallback_regions, [])
  blocked_zones                   = try(var.provider_config.blocked_zones, [])
  blocked_machine_types           = try(var.provider_config.blocked_machine_types, [])
  control_plane_machine_types     = length(var.control_plane_instance_types) > 0 ? var.control_plane_instance_types : [var.control_plane_instance_type]
  worker_machine_types            = length(var.worker_instance_types) > 0 ? var.worker_instance_types : [var.worker_instance_type]
  control_plane_boot_disk_size_gb = var.disk_gb
  worker_boot_disk_size_gb        = var.disk_gb
  boot_disk_type                  = try(var.provider_config.boot_disk_type, "pd-balanced")
  network                         = try(var.provider_config.network, "default")
  subnetwork                      = try(var.provider_config.subnetwork, null)
  ssh_user                        = var.ssh_user
  ssh_public_key                  = var.ssh_public_key
  ssh_source_ranges               = try(var.provider_config.ssh_source_ranges, ["0.0.0.0/0"])
  kubernetes_api_source_ranges    = try(var.provider_config.kubernetes_api_source_ranges, ["0.0.0.0/0"])
  wireguard_source_ranges         = var.enable_wireguard_firewall ? ["0.0.0.0/0"] : []
  public_ip_nodes                 = var.public_ip_nodes
  custom_firewall_rules = [
    {
      name          = "ingress-http-https"
      protocol      = "tcp"
      ports         = ["80", "443"]
      source_ranges = ["0.0.0.0/0"]
      target        = "all"
    }
  ]

  labels = {
    managed-by     = "a8s-provisioner"
    a8s-cluster-id = replace(var.cluster_id, "-", "")
  }
}
